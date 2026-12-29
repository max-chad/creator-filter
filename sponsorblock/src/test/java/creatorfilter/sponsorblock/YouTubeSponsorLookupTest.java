// SPDX-License-Identifier: MIT
package creatorfilter.sponsorblock;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.List;

/** Synthetic fixtures. Never contacts a server. Run with assertions enabled. */
public final class YouTubeSponsorLookupTest {
    private static JSONObject row(String category, String action, Object seconds, Object start, Object end)
            throws Exception {
        return new JSONObject().put("category", category).put("actionType", action).put("videoDuration", seconds)
                .put("segment", new JSONArray().put(start).put(end));
    }

    public static void main(String[] args) throws Exception {
        if (!YouTubeSponsorLookupTest.class.desiredAssertionStatus()) throw new AssertionError("Run with -ea");
        String id = "Ab_12-Cd345";
        String endpoint = "https://sponsor.ajay.app/api/skipSegments/dfd6?service=YouTube&category=sponsor&actionType=skip";
        YouTubeSponsorLookup lookup = new YouTubeSponsorLookup("https://youtu.be/" + id + "?si=tracking");
        assert endpoint.equals(lookup.requestUrl());
        for (String domain : new String[] {"youtube.com", "www.youtube.com", "m.youtube.com"}) {
            String url = "https://" + domain + "/watch?list=xyz&v=" + id + "&t=18s#ignored";
            assert endpoint.equals(new YouTubeSponsorLookup(url).requestUrl());
        }
        for (String url : new String[] {
                null, id, "https://x.com/person/status/12345", "https://x.com/watch?v=" + id,
                "https://t.co/" + id, "https://youtube.com.example.org/watch?v=" + id,
                "https://evil@youtu.be/" + id, "http://youtu.be/" + id,
                "https://youtu.be/" + id + "/extra", "https://youtu.be/short",
                "https://youtube.com/watch?v=" + id + "&v=" + id,
                "https://youtube.com/watch?%76=other&v=" + id
        }) {
            try {
                new YouTubeSponsorLookup(url);
                throw new AssertionError("Unexpected link accepted");
            } catch (IllegalArgumentException expected) { }
        }

        JSONArray rows = new JSONArray()
                .put(row("sponsor", "skip", 60, 33.25, 45.999))
                .put(row("selfpromo", "skip", 60, 3, 5))
                .put(row("sponsor", "full", 60, 0, 60))
                .put(row("sponsor", "skip", 60, -1, 2))
                .put(row("sponsor", "skip", 60, 8, 4))
                .put(row("sponsor", "skip", 60, 5, 65))
                .put(row("sponsor", "skip", 60, "10", 11))
                .put(row("sponsor", "skip", 60, 15, 15.0001))
                .put(row("sponsor", "skip", 80, 5, 6))
                .put(row("sponsor", "skip", 0, 5, 6))
                .put(row("sponsor", "skip", 60, 0, 2.123))
                .put(new JSONObject()).put(false);
        JSONArray response = new JSONArray()
                .put(new JSONObject().put("videoID", "otherVideo1").put("segments", rows))
                .put(new JSONObject().put("videoID", id).put("segments", rows));
        List<YouTubeSponsorLookup.Segment> found = lookup.segments(new JSONArray(response.toString()), 60400);
        assert found.size() == 2;
        assert found.get(0).startMs == 0 && found.get(0).endMs == 2123;
        assert found.get(1).startMs == 33250 && found.get(1).endMs == 45999;
        assert lookup.segments(new JSONArray(), 60000).isEmpty();
        assert lookup.segments(response, 120000).isEmpty();
        try {
            lookup.segments(response, 0);
            throw new AssertionError("Unknown duration accepted");
        } catch (IllegalArgumentException expected) { }
        System.out.println("SponsorBlock adapter checks passed");
    }
}
