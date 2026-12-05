package dev.vibeplaylist.playlist;

import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.springframework.stereotype.Component;

import dev.vibeplaylist.llm.GeneratedPlaylist;

/**
 * Hand-picked mixes served when the LLM is down or keeps returning junk, so the
 * user still gets a real playlist instead of an error. Chosen by simple keyword
 * match on the mood (English + common Hinglish words); first match wins.
 * Each mix has Hindi and English songs; both or no language chosen gives half of each.
 */
@Component
public class FallbackPlaylists {

    private record Mix(Pattern keywords, String name, String description, List<Track> hindi, List<Track> english) {

        GeneratedPlaylist in(Set<SongLanguage> languages) {
            List<Track> tracks = languages.size() == 1
                    ? (languages.contains(SongLanguage.HINDI) ? hindi : english)
                    : Stream.concat(hindi.stream().limit(6), english.stream().limit(6)).toList();
            return new GeneratedPlaylist(name, description, tracks);
        }
    }

    private static Pattern words(String... words) {
        return Pattern.compile("\\b(" + String.join("|", words) + ")\\b", Pattern.CASE_INSENSITIVE);
    }

    private static Track t(String title, String artist) {
        return new Track(title, artist);
    }

    private static final List<Mix> MIXES = List.of(
            new Mix(words("debug", "debugging", "code", "coding", "exam", "exams", "study", "studying", "focus",
                    "padhai", "deadline", "assignment", "homework",
                    "work(?!\\s*out)", "working(?!\\s+out)"), // "working out" is the gym, not the desk
                    "Deep Focus", "Steady, low-distraction tracks to get you through the grind.",
                    List.of(
                            t("Kun Faya Kun", "A.R. Rahman"),
                            t("Ilahi", "Arijit Singh"),
                            t("Safarnama", "Lucky Ali"),
                            t("Phir Se Ud Chala", "Mohit Chauhan"),
                            t("Khaabon Ke Parinday", "Mohit Chauhan"),
                            t("Iktara", "Kavita Seth"),
                            t("Aashayein", "KK"),
                            t("Aazaadiyan", "Amit Trivedi")),
                    List.of(
                            t("Midnight City", "M83"),
                            t("Teardrop", "Massive Attack"),
                            t("Retrograde", "James Blake"),
                            t("Youth", "Daughter"),
                            t("Night Owl", "Galimatias"),
                            t("Let It Happen", "Tame Impala"),
                            t("Holocene", "Bon Iver"),
                            t("Bloom", "The Paper Kites"))),
            new Mix(words("party", "dance", "dancing", "gym", "work\\s*out", "working\\s+out", "trip", "roadtrip", "hype",
                    "celebrate", "celebration", "wedding", "shaadi", "naach"),
                    "Turn It Up", "High-energy anthems for when the volume needs to go up.",
                    List.of(
                            t("Kala Chashma", "Badshah"),
                            t("London Thumakda", "Labh Janjua"),
                            t("Badtameez Dil", "Benny Dayal"),
                            t("Malhari", "Vishal Dadlani"),
                            t("Zinda", "Siddharth Mahadevan"),
                            t("Gallan Goodiyaan", "Yashita Sharma"),
                            t("Ghungroo", "Arijit Singh"),
                            t("Nashe Si Chadh Gayi", "Arijit Singh")),
                    List.of(
                            t("Uptown Funk", "Mark Ronson"),
                            t("Can't Stop the Feeling!", "Justin Timberlake"),
                            t("Levitating", "Dua Lipa"),
                            t("Lean On", "Major Lazer"),
                            t("Blinding Lights", "The Weeknd"),
                            t("Shut Up and Dance", "WALK THE MOON"),
                            t("Don't Start Now", "Dua Lipa"),
                            t("Titanium", "David Guetta"))),
            new Mix(words("rain", "rainy", "barish", "baarish", "monsoon", "chai", "cozy", "cosy", "sad", "low",
                    "nostalgic", "nostalgia", "calm", "sleep", "sleepy", "udaas", "yaad", "lonely", "chill"),
                    "Cozy & Calm", "Soft, warm songs for slow evenings and quiet thoughts.",
                    List.of(
                            t("Rimjhim Gire Sawan", "Kishore Kumar"),
                            t("Lag Ja Gale", "Lata Mangeshkar"),
                            t("Tum Se Hi", "Mohit Chauhan"),
                            t("O Sanam", "Lucky Ali"),
                            t("Kasoor", "Prateek Kuhad"),
                            t("Baarishein", "Anuv Jain"),
                            t("Tujhe Kitna Chahne Lage", "Arijit Singh"),
                            t("Choo Lo", "The Local Train")),
                    List.of(
                            t("Come Away With Me", "Norah Jones"),
                            t("Banana Pancakes", "Jack Johnson"),
                            t("Yellow", "Coldplay"),
                            t("Riptide", "Vance Joy"),
                            t("cold/mess", "Prateek Kuhad"),
                            t("Skinny Love", "Bon Iver"),
                            t("Fix You", "Coldplay"),
                            t("Let Her Go", "Passenger"))));

    private static final Mix DEFAULT = new Mix(null, "Good Vibes Only", "Feel-good songs to lift whatever the day brings.",
                    List.of(
                            t("Dil Chahta Hai", "Shankar Mahadevan"),
                            t("Love You Zindagi", "Jasleen Royal"),
                            t("Matargashti", "Mohit Chauhan"),
                            t("Kho Gaye Hum Kahan", "Prateek Kuhad"),
                            t("Sooraj Dooba Hain", "Arijit Singh"),
                            t("Señorita", "Farhan Akhtar"),
                            t("Phir Se Ud Chala", "Mohit Chauhan"),
                            t("Khaabon Ke Parinday", "Mohit Chauhan")),
                    List.of(
                            t("Here Comes the Sun", "The Beatles"),
                            t("Budapest", "George Ezra"),
                            t("Sunflower", "Post Malone"),
                            t("Good as Hell", "Lizzo"),
                            t("Walking on Sunshine", "Katrina and the Waves"),
                            t("On Top of the World", "Imagine Dragons"),
                            t("Happy", "Pharrell Williams"),
                            t("Best Day of My Life", "American Authors")));

    public GeneratedPlaylist pick(String mood, Set<SongLanguage> languages) {
        return MIXES.stream()
                .filter(mix -> mix.keywords().matcher(mood).find())
                .findFirst()
                .orElse(DEFAULT)
                .in(languages);
    }
}
