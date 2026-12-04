package dev.vibeplaylist.playlist;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class DeviceTest {

    private static final String IPHONE = "Mozilla/5.0 (iPhone; CPU iPhone OS 18_1 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/18.1 Mobile/15E148 Safari/604.1";
    private static final String ANDROID_PHONE = "Mozilla/5.0 (Linux; Android 15; Pixel 9) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36";
    private static final String MAC_CHROME = "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36";
    private static final String WINDOWS_FIREFOX = "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:133.0) Gecko/20100101 Firefox/133.0";

    @Test
    void phonesAreMobile() {
        assertThat(Device.of(null, IPHONE)).isEqualTo(Device.MOBILE);
        assertThat(Device.of(null, ANDROID_PHONE)).isEqualTo(Device.MOBILE);
    }

    @Test
    void computersAreDesktop() {
        assertThat(Device.of(null, MAC_CHROME)).isEqualTo(Device.DESKTOP);
        assertThat(Device.of(null, WINDOWS_FIREFOX)).isEqualTo(Device.DESKTOP);
    }

    @Test
    void chromesMobileHintIsTrustedOverTheUserAgent() { // Chrome can send a trimmed user agent; Sec-CH-UA-Mobile is exact
        assertThat(Device.of("?1", MAC_CHROME)).isEqualTo(Device.MOBILE);
        assertThat(Device.of("?0", ANDROID_PHONE)).isEqualTo(Device.DESKTOP);
    }

    @Test
    void noUserAgentIsUnknown() {
        assertThat(Device.of(null, null)).isEqualTo(Device.UNKNOWN);
        assertThat(Device.of(null, " ")).isEqualTo(Device.UNKNOWN);
    }
}
