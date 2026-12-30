package com.testlum.starter.failure;

import org.apache.commons.lang3.StringUtils;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

/**
 * The readable part of a failure: starts at the outermost Testlum exception, so the wrappers a container
 * puts around it are left out, and goes down to the root cause. A failure with no Testlum exception in it
 * is explained by its root cause alone.
 */
final class CauseChain {

    private static final String OWN_PACKAGE = "com.testlum.";
    private static final String CAUSED_BY = "Caused by: ";

    private final List<Throwable> links;

    private CauseChain(final List<Throwable> links) {
        this.links = links;
    }

    static CauseChain of(final Throwable failure) {
        List<Throwable> all = unwrap(failure);
        for (int index = 0; index < all.size(); index++) {
            if (isOwn(all.get(index))) {
                return new CauseChain(all.subList(index, all.size()));
            }
        }
        return new CauseChain(all.subList(all.size() - 1, all.size()));
    }

    Throwable root() {
        return links.get(links.size() - 1);
    }

    List<String> lines() {
        List<String> lines = new ArrayList<>();
        String shown = null;
        for (Throwable link : links) {
            String text = textOf(link);
            if (shown == null || !shown.contains(text)) {
                lines.add(shown == null ? text : CAUSED_BY + text);
                shown = text;
            }
        }
        return lines;
    }

    private static List<Throwable> unwrap(final Throwable failure) {
        List<Throwable> all = new ArrayList<>();
        Set<Throwable> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        Throwable current = failure;
        while (current != null && seen.add(current)) {
            all.add(current);
            current = current.getCause();
        }
        return all;
    }

    private static boolean isOwn(final Throwable link) {
        return link.getClass().getName().startsWith(OWN_PACKAGE);
    }

    private static String textOf(final Throwable link) {
        String message = link.getMessage();
        return StringUtils.isBlank(message) ? link.getClass().getSimpleName() : message;
    }
}
