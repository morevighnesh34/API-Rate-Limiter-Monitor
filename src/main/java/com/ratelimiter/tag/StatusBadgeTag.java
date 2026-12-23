package com.ratelimiter.tag;

import jakarta.servlet.jsp.JspException;
import jakarta.servlet.jsp.JspWriter;
import jakarta.servlet.jsp.tagext.SimpleTagSupport;
import java.io.IOException;
import java.util.Locale;

public class StatusBadgeTag extends SimpleTagSupport {

    private String status;

    public void setStatus(String status) {
        this.status = status;
    }

    @Override
    public void doTag() throws JspException, IOException {
        String normalized = status == null ? "UNKNOWN" : status.trim().toUpperCase(Locale.ROOT);
        String cssClass;
        String label;
        switch (normalized) {
            case "ALLOWED" -> {
                cssClass = "badge-allowed";
                label = "ALLOWED";
            }
            case "BLOCKED" -> {
                cssClass = "badge-blocked";
                label = "BLOCKED";
            }
            default -> {
                cssClass = "badge-unknown";
                label = "UNKNOWN";
            }
        }

        JspWriter out = getJspContext().getOut();
        out.write("<span class=\"badge " + cssClass + "\">" + label + "</span>");
    }
}