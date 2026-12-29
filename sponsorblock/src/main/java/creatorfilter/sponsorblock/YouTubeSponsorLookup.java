// SPDX-License-Identifier: MIT
package creatorfilter.sponsorblock;

import org.json.JSONArray;
import org.json.JSONObject;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** Read-only SponsorBlock lookup for one explicitly shared YouTube video. No network I/O. */
public final class YouTubeSponsorLookup {
    private final String videoId;

    public YouTubeSponsorLookup(String sharedLink) {
        if (sharedLink == null) throw new IllegalArgumentException("Missing video link");
        URI link = URI.create(sharedLink);
        String host = link.getRawAuthority();
        String path = link.getRawPath();
        String id = null;
        if ("https".equalsIgnoreCase(link.getScheme())) {
            if ("youtu.be".equalsIgnoreCase(host) && path.startsWith("/")) {
                id = path.substring(1);
            } else if (("youtube.com".equalsIgnoreCase(host) || "www.youtube.com".equalsIgnoreCase(host)
                    || "m.youtube.com".equalsIgnoreCase(host)) && "/watch".equals(path)
                    && link.getRawQuery() != null) {
                for (String part : link.getRawQuery().split("&")) {
                    String[] pair = part.split("=", 2);
                    if (pair[0].contains("%")) throw new IllegalArgumentException("Encoded query key");
                    if (!"v".equals(pair[0])) continue;
                    if (id != null || pair.length != 2) throw new IllegalArgumentException("Ambiguous video ID");
                    id = pair[1];
                }
            }
        }
        if (id == null || !id.matches("[A-Za-z0-9_-]{11}")) {
            throw new IllegalArgumentException("Expected a direct YouTube watch or youtu.be link");
        }
        videoId = id;
    }

    /** The server receives a four-character hash prefix. Several videos can share it. */
    public String requestUrl() {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(videoId.getBytes(StandardCharsets.US_ASCII));
            String prefix = String.format(Locale.ROOT, "%02x%02x", hash[0] & 255, hash[1] & 255);
            return "https://sponsor.ajay.app/api/skipSegments/" + prefix
                    + "?service=YouTube&category=sponsor&actionType=skip";
        } catch (NoSuchAlgorithmException e) {
            throw new AssertionError(e);
        }
    }

    /** A manual suggestion in the original YouTube video's timebase. */
    public static final class Segment {
        public final long startMs, endMs;

        private Segment(long startMs, long endMs) {
            this.startMs = startMs;
            this.endMs = endMs;
        }
    }

    /** Pass the hash-prefix response and known player duration. Ignore stale or malformed rows. */
    public List<Segment> segments(JSONArray videos, long durationMs) {
        if (durationMs <= 0) throw new IllegalArgumentException("Unknown video duration");
        List<Segment> result = new ArrayList<>();
        for (int i = 0; i < videos.length(); i++) {
            JSONObject video = videos.optJSONObject(i);
            if (video == null || !videoId.equals(video.opt("videoID"))) continue;
            JSONArray rows = video.optJSONArray("segments");
            if (rows == null) continue;
            for (int j = 0; j < rows.length(); j++) {
                JSONObject row = rows.optJSONObject(j);
                if (row == null || !"sponsor".equals(row.opt("category"))
                        || !"skip".equals(row.opt("actionType"))) continue;
                JSONArray times = row.optJSONArray("segment");
                if (times == null || times.length() != 2) continue;
                double start = millis(times.opt(0));
                double end = millis(times.opt(1));
                double duration = millis(row.opt("videoDuration"));
                // SponsorBlock reports duration in seconds, which may be rounded.
                if (duration > 0 && Math.abs(duration - durationMs) <= 1000
                        && start >= 0 && end <= durationMs && Math.round(end) > Math.round(start)) {
                    result.add(new Segment(Math.round(start), Math.round(end)));
                }
            }
        }
        result.sort(Comparator.comparingLong(s -> s.startMs));
        return result;
    }

    private static double millis(Object seconds) {
        return seconds instanceof Number ? ((Number) seconds).doubleValue() * 1000 : Double.NaN;
    }
}
