package com.ratelimiter.tag;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockPageContext;

class StatusBadgeTagTest {

    @Test
    void rendersAllowedStatusBadge() throws Exception {
        assertEquals(
                "<span class=\"badge badge-allowed\">ALLOWED</span>",
                renderBadge("allowed")
        );
    }

    @Test
    void rendersBlockedStatusBadge() throws Exception {
        assertEquals(
                "<span class=\"badge badge-blocked\">BLOCKED</span>",
                renderBadge("BLOCKED")
        );
    }

    @Test
    void rendersSafeUnknownBadgeForMissingOrUnexpectedStatus() throws Exception {
        assertEquals(
                "<span class=\"badge badge-unknown\">UNKNOWN</span>",
                renderBadge("<script>alert(1)</script>")
        );
        assertEquals(
                "<span class=\"badge badge-unknown\">UNKNOWN</span>",
                renderBadge(null)
        );
    }

    private String renderBadge(String status) throws Exception {
        MockPageContext pageContext = new MockPageContext();
        StatusBadgeTag tag = new StatusBadgeTag();
        tag.setJspContext(pageContext);
        tag.setStatus(status);
        tag.doTag();
        return pageContext.getContentAsString();
    }
}