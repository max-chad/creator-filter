import creatorfilter.CreatorFilter;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

public class CorePredictions {
    public static void main(String[] args) throws Exception {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
        String text;
        while ((text = in.readLine()) != null) {
            int tab = text.indexOf('\t');
            System.out.println(tab < 0 ? CreatorFilter.detect(text)
                    : CreatorFilter.detect(text.substring(tab + 1), Double.parseDouble(text.substring(0, tab)), 0.85));
        }
    }
}
