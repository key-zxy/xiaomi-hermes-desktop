package local.xiaohe.relay;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.Reader;
import java.text.Normalizer;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/** Compile Mandarin ppinyin (initial + toned final) against the actual model vocabulary. */
public final class PhoneWakeRule {
    private static final String[] INITIALS = {"zh","ch","sh","b","p","m","f","d","t","n",
            "l","g","k","h","j","q","x","r","z","c","s","y","w"};
    private static final String TONED = "\u0304\u0301\u030c\u0300";
    private PhoneWakeRule() {}

    static String normalizePhrase(String phrase) {
        if (phrase == null || phrase.length() > 24)
            throw new IllegalArgumentException("唤醒词请输入 3 到 12 个汉字");
        String clean = Normalizer.normalize(phrase, Normalizer.Form.NFKC).trim();
        int length = clean.codePointCount(0, clean.length());
        if (length < 3 || length > 12
                || !clean.codePoints().allMatch(c -> Character.UnicodeScript.of(c) == Character.UnicodeScript.HAN))
            throw new IllegalArgumentException("唤醒词请输入 3 到 12 个汉字");
        return clean;
    }

    public static String compile(String phrase, String pinyin, Reader modelTokens) throws IOException {
        String clean = normalizePhrase(phrase);
        if (pinyin == null || pinyin.length() > 160)
            throw new IllegalArgumentException("请逐字填写拼音，使用空格隔开");
        String[] syllables = pinyin.trim().toLowerCase(Locale.ROOT).split("[\\s'’]+");
        if (syllables.length != clean.codePointCount(0, clean.length()))
            throw new IllegalArgumentException("拼音音节数要和汉字数相同");
        Set<String> vocab = new HashSet<>();
        BufferedReader lines = new BufferedReader(modelTokens);
        for (String line; (line = lines.readLine()) != null;) {
            String[] pair = line.trim().split("\\s+", 2);
            if (pair.length == 2) vocab.add(pair[0]);
        }
        if (vocab.isEmpty()) throw new IOException("Wake vocabulary is empty");
        StringBuilder rule = new StringBuilder();
        for (String syllable : syllables) {
            String toned = tone(syllable);
            // With ppinyin, a vowel-initial syllable uses one token; the rest use
            // the longest valid initial followed by a supported final. For example,
            // xiao3 -> x iǎo, but ai4 -> ài.
            boolean found = false;
            for (String initial : INITIALS) {
                if (!toned.startsWith(initial) || toned.length() == initial.length()
                        || !vocab.contains(initial)) continue;
                String rest = toned.substring(initial.length());
                if (!vocab.contains(rest)) continue;
                rule.append(initial).append(' ').append(rest).append(' ');
                found = true;
                break;
            }
            if (!found) {
                if (!vocab.contains(toned))
                    throw new IllegalArgumentException("模型不支持这个拼音音节：" + syllable);
                rule.append(toned).append(' ');
            }
        }
        return rule.append('@').append(clean).toString();
    }

    private static String tone(String input) {
        String s = Normalizer.normalize(input.replace("u:", "ü").replace('v','ü'), Normalizer.Form.NFC);
        if (s.isEmpty() || s.length() > 10)
            throw new IllegalArgumentException("拼音格式不正确");
        int tone = 0;
        char end = s.charAt(s.length()-1);
        if (end >= '1' && end <= '5') {
            tone = end-'0'; s=s.substring(0,s.length()-1);
        }
        // Match existing Unicode tone marks too, retaining the diaeresis on ü.
        String nfd = Normalizer.normalize(s, Normalizer.Form.NFD);
        StringBuilder letters = new StringBuilder();
        for (int i=0;i<nfd.length();i++) {
            char c=nfd.charAt(i);
            int mark = TONED.indexOf(c);
            if (mark >= 0) {
                if (tone != 0) throw new IllegalArgumentException("一个音节只能标一个声调");
                tone=mark+1;
            } else if ((c >= 'a' && c <= 'z') || c=='\u0308') letters.append(c);
            else throw new IllegalArgumentException("拼音请使用声调符号或数字 1 到 5");
        }
        String stem=Normalizer.normalize(letters.toString(), Normalizer.Form.NFC);
        if (!stem.matches("[a-zü]{1,6}"))
            throw new IllegalArgumentException("拼音格式不正确");
        int v=stem.indexOf('a');
        if(v<0)v=stem.indexOf('e');
        if(v<0)v=stem.indexOf("ou");
        if(v<0)for(int i=stem.length()-1;i>=0;i--)if("aeiouü".indexOf(stem.charAt(i))>=0){v=i;break;}
        if(v<0)throw new IllegalArgumentException("拼音缺少韵母");
        if(tone==0||tone==5)return stem;
        return Normalizer.normalize(stem.substring(0,v+1)+TONED.charAt(tone-1)+stem.substring(v+1),
                Normalizer.Form.NFC);
    }
}