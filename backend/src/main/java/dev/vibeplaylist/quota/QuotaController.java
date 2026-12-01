package dev.vibeplaylist.quota;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RestController;

import dev.vibeplaylist.guest.GuestIdFilter;

@RestController
public class QuotaController {

    private final QuotaService quota;

    public QuotaController(QuotaService quota) {
        this.quota = quota;
    }

    /** "3 of 5 left today". @RequestAttribute reads the ID that GuestIdFilter put on the request. */
    @GetMapping("/api/me/quota")
    public QuotaStatus myQuota(@RequestAttribute(GuestIdFilter.ATTRIBUTE) String guestId) {
        return quota.status(guestId);
    }
}
