# Manual SponsorBlock suggestions for a shared YouTube link

[YouTubeSponsorLookup.java](src/main/java/creatorfilter/sponsorblock/YouTubeSponsorLookup.java) is an optional Android adapter. It prepares a read-only request and checks the response locally. It cannot make network requests, skip media, vote or submit segments.

Use it only for a YouTube video the viewer selected. A YouTube link inside a post can point to a different edit from a native X video. [SponsorBlock has no X service](https://github.com/ajayyy/SponsorBlockServer/blob/master/src/types/segments.model.ts). Never send an X ID or transfer a YouTube segment to another upload.

## Use on Android

Copy the class with the [MIT notice](../LICENSE). Android provides `org.json`. The adapter accepts direct HTTPS `youtube.com/watch?v=…` and `youtu.be/…` links, including `www` and `m` watch pages. It rejects redirects, bare IDs and ambiguous watch links.

```java
import creatorfilter.sponsorblock.YouTubeSponsorLookup;
import org.json.JSONArray;

// After the viewer selects an explicit YouTube link
YouTubeSponsorLookup lookup = new YouTubeSponsorLookup(sharedLink);
String url = lookup.requestUrl();

// After the viewer requests community information and the host gets HTTP 200
for (YouTubeSponsorLookup.Segment s : lookup.segments(new JSONArray(responseBody), playerDurationMs)) {
    // Display s.startMs and s.endMs as suggestions for the same video.
}
```

The host owns the [API request](https://wiki.sponsor.ajay.app/w/API_Docs). GET the fixed HTTPS URL off the UI thread after consent, without cookies, authorization headers, a referrer or redirects. Limit response size and request time. Treat HTTP 404 as no suggestions. On errors or an unknown duration, leave playback unchanged. A lookup reveals the first four hexadecimal characters of the video ID's SHA-256 digest and the client's IP to the server. It omits the raw ID and sharing parameters. This reduces disclosure but cannot guarantee anonymity.

The adapter checks the full ID locally, accepts only `sponsor` rows marked `skip`, and returns intervals sorted by start time. It discards out-of-range intervals and rows with missing, zero or mismatched durations. It allows up to one second of rounding difference. Keep community results separate from local model predictions.

Attribute any displayed results to [SponsorBlock](https://sponsor.ajay.app/) under [CC BY-NC-SA 4.0](https://github.com/ajayyy/SponsorBlock/wiki/Database-and-API-License). [Automatic submissions are prohibited](https://wiki.sponsor.ajay.app/w/Automating_submissions).

## Run offline checks

Use JDK 17 and a local JVM implementation of Android's JSON classes. From the repository root, place [android-json](https://repo.maven.apache.org/maven2/com/vaadin/external/google/android-json/0.0.20131108.vaadin1/android-json-0.0.20131108.vaadin1.jar) at `build/android-json.jar`. Its SHA-256 is `dfb7bae2f404cfe0b72b4d23944698cb716b7665171812a0a4d0f5926c0fac79`. The jar is only for JVM tests.

```sh
javac --release 8 -cp build/android-json.jar -d build/sponsorblock sponsorblock/src/main/java/creatorfilter/sponsorblock/YouTubeSponsorLookup.java sponsorblock/src/test/java/creatorfilter/sponsorblock/YouTubeSponsorLookupTest.java
java -ea -cp "build/sponsorblock:build/android-json.jar" creatorfilter.sponsorblock.YouTubeSponsorLookupTest
```

On Windows, use `;` between the two Java classpath entries. All test inputs are synthetic.
