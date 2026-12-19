#!/usr/bin/env python3
"""Patch a staging copy of the installed relay, refusing unrecognized anchors."""
import argparse
from pathlib import Path


def patch(body: str) -> str:
    def replace(old, new):
        nonlocal body
        if body.count(old) != 1:
            raise ValueError("Unrecognized or already-patched relay: " + old.splitlines()[0])
        body = body.replace(old, new, 1)

    replace('gain=12.0, channel=0, idle=40):', 'gain=12.0, channel=0, idle=40, initial=None, control=None, voice_local=False):')
    replace('    kind, body = await asyncio.wait_for(read_frame(reader), 8)\n',
            '    kind, body = initial if initial is not None else await asyncio.wait_for(read_frame(reader), 8)\n')
    replace('async def launch(bind, port, speaker, token, backend, **options):',
            'async def launch(bind, port, speaker, token, backend, *, control=None, voice_local=False, **options):')
    replace('            if busy or not peer or peer[0] != speaker:\n                return\n            busy = active = True\n            await conversation(reader, writer, token, backend, **options)',
            '''            if not peer or peer[0] != speaker:
                return
            initial = None
            if control is not None:
                from xiaohe_control_bridge import KIND
                initial = await asyncio.wait_for(read_frame(reader), 8)
                if initial[0] == KIND:
                    await control.accept(reader, writer, initial[1])
                    return
            if busy:
                return
            busy = active = True
            await conversation(reader, writer, token, backend, initial=initial, control=control, voice_local=voice_local, **options)''')
    replace('        srv = await launch(bind, port, speaker, token, Hermes(env),',
            '''        control = None
        local = None
        if env.get("LX04_CONTROL_KEY"):
            from xiaohe_control_bridge import ControlBridge, secure_socket_path
            control = ControlBridge(env["LX04_CONTROL_KEY"], token)
            local = await control.run_local(secure_socket_path())
            stack.callback(local.close)
        voice_local = env.get("LX04_VOICE_LOCAL_CONTROLS") == "1"
        srv = await launch(bind, port, speaker, token, Hermes(env), control=control, voice_local=voice_local,''')

    legacy_start = '            if user.strip('
    legacy = next((line for line in body.splitlines() if line.startswith(legacy_start) and '结束对话' in line), None)
    if legacy is None:
        raise ValueError("Unrecognized legacy voice END branch")
    replace(legacy,
            '''            query = None
            if voice_local:
                from xiaohe_voice_controls import adjust, answer as device_answer, classify
                query = classify(user)
            if query == "end" or (not voice_local and ''' + legacy.strip()[3:-1] + '''):''')
    replace('            answer, response_id = await asyncio.to_thread(backend.reply, user, previous_id)',
            '''            if isinstance(query, tuple):
                answer, response_id = await adjust(control, query), previous_id
            elif query is not None:
                answer, response_id = await device_answer(control, query), previous_id
            else:
                answer, response_id = await asyncio.to_thread(backend.reply, user, previous_id)''')
    return body


def main():
    ap = argparse.ArgumentParser(description=__doc__)
    ap.add_argument("original", type=Path)
    ap.add_argument("staging_output", type=Path)
    args = ap.parse_args()
    if args.original.resolve() == args.staging_output.resolve():
        ap.error("staging output cannot be the original file")
    body = patch(args.original.read_text(encoding="utf-8"))
    compile(body, str(args.staging_output), "exec")
    with args.staging_output.open("x", encoding="utf-8", newline="\n") as out:
        out.write(body)


if __name__ == "__main__":
    main()
