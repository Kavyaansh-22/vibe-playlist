package dev.vibeplaylist.playlist;

import java.util.List;
import java.util.regex.Pattern;

import org.springframework.stereotype.Component;

import dev.vibeplaylist.llm.GeneratedPlaylist;

/**
 * Hand-picked mixes served when the LLM is down or keeps returning junk, so the
 * user still gets a real playlist instead of an error. Chosen by simple keyword
 * match on the mood (English + common Hinglish words); first match wins.
 */
@Component
public class FallbackPlaylists {

    private record Mix(Pattern keywords, GeneratedPlaylist playlist) {}

    private static Pattern words(String... words) {
        return Pattern.compile("\\b(" + String.join("|", words) + ")\\b", Pattern.CASE_INSENSITIVE);
    }

    private static Track t(String title, String artist) {
        return new Track(title, artist);
    }

    private static final List<Mix> MIXES = List.of(
            new Mix(words("debug", "debugging", "code", "coding", "exam", "exams", "study", "studying", "focus",
                    "padhai", "deadline", "assignment", "homework", "work", "working"),
                    new GeneratedPlaylist("Deep Focus", "Steady, low-distraction tracks to get you through the grind.", List.of(
                            t("Experience", "Ludovico Einaudi"),
                            t("Nuvole Bianche", "Ludovico Einaudi"),
                            t("Strobe", "deadmau5"),
                            t("Intro", "The xx"),
                            t("Weightless", "Marconi Union"),
                            t("Midnight City", "M83"),
                            t("Time", "Hans Zimmer"),
                            t("Kun Faya Kun", "A.R. Rahman"),
                            t("Ilahi", "Arijit Singh"),
                            t("Safarnama", "Lucky Ali"),
                            t("Night Owl", "Galimatias")))),
            new Mix(words("party", "dance", "dancing", "gym", "workout", "trip", "roadtrip", "hype", "celebrate",
                    "celebration", "wedding", "shaadi", "naach"),
                    new GeneratedPlaylist("Turn It Up", "High-energy anthems for when the volume needs to go up.", List.of(
                            t("Kala Chashma", "Badshah"),
                            t("London Thumakda", "Labh Janjua"),
                            t("Badtameez Dil", "Benny Dayal"),
                            t("Malhari", "Vishal Dadlani"),
                            t("Zinda", "Siddharth Mahadevan"),
                            t("Brown Munde", "AP Dhillon"),
                            t("Uptown Funk", "Mark Ronson"),
                            t("Can't Stop the Feeling!", "Justin Timberlake"),
                            t("Levitating", "Dua Lipa"),
                            t("Lean On", "Major Lazer"),
                            t("Blinding Lights", "The Weeknd")))),
            new Mix(words("rain", "rainy", "barish", "baarish", "monsoon", "chai", "cozy", "cosy", "sad", "low",
                    "nostalgic", "nostalgia", "calm", "sleep", "sleepy", "udaas", "yaad", "lonely", "chill"),
                    new GeneratedPlaylist("Cozy & Calm", "Soft, warm songs for slow evenings and quiet thoughts.", List.of(
                            t("Rimjhim Gire Sawan", "Kishore Kumar"),
                            t("Lag Ja Gale", "Lata Mangeshkar"),
                            t("Tum Se Hi", "Mohit Chauhan"),
                            t("O Sanam", "Lucky Ali"),
                            t("Kasoor", "Prateek Kuhad"),
                            t("cold/mess", "Prateek Kuhad"),
                            t("Baarishein", "Anuv Jain"),
                            t("Come Away With Me", "Norah Jones"),
                            t("Banana Pancakes", "Jack Johnson"),
                            t("Yellow", "Coldplay"),
                            t("Riptide", "Vance Joy")))));

    private static final GeneratedPlaylist DEFAULT = new GeneratedPlaylist(
            "Good Vibes Only", "Feel-good songs to lift whatever the day brings.", List.of(
                    t("Dil Chahta Hai", "Shankar Mahadevan"),
                    t("Love You Zindagi", "Jasleen Royal"),
                    t("Matargashti", "Mohit Chauhan"),
                    t("Phir Se Ud Chala", "Mohit Chauhan"),
                    t("Kho Gaye Hum Kahan", "Prateek Kuhad"),
                    t("Here Comes the Sun", "The Beatles"),
                    t("Budapest", "George Ezra"),
                    t("Sunflower", "Post Malone"),
                    t("Good as Hell", "Lizzo"),
                    t("Walking on Sunshine", "Katrina and the Waves"),
                    t("On Top of the World", "Imagine Dragons")));

    public GeneratedPlaylist pick(String mood) {
        return MIXES.stream()
                .filter(mix -> mix.keywords().matcher(mood).find())
                .map(Mix::playlist)
                .findFirst()
                .orElse(DEFAULT);
    }
}
