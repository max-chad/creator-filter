package app.morphe.extension.newx.postfilter;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** Match content against the checkout's own normalized phrase matcher. */
public class PikoPredictions {
    public static void main(String[] args) throws Exception {
        List<String> phrases = new ArrayList<>();
        for (String phrase : args) phrases.add(PostFilterRule.normalize(phrase));
        PhraseMatcher matcher = PhraseMatcher.of(phrases);
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
        String text;
        while ((text = in.readLine()) != null) {
            System.out.println(matcher.matches(PostFilterRule.normalize(text)) ? "Y" : "N");
        }
    }
}
