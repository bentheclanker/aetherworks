package com.aetherworks.guide;

import java.util.ArrayList;
import java.util.List;

/** Divides a column of blocks into pages. */
public final class PageFlow {
    public interface Block {
        int height();

        /** Space below, dropped at the foot of a page. */
        int gap();

        /** Whether this must share a page with the block after it, as a heading does. */
        boolean keepWithNext();
    }

    /** A block taller than a page gets a page to itself. */
    public static <B extends Block> List<List<B>> pages(List<B> blocks, int pageHeight) {
        List<List<B>> pages = new ArrayList<>();
        List<B> page = new ArrayList<>();
        int used = 0;
        for (int i = 0; i < blocks.size(); ) {
            // Take a heading and what follows it together.
            int end = i;
            while (end < blocks.size() - 1 && blocks.get(end).keepWithNext()) end++;
            List<B> group = blocks.subList(i, end + 1);
            if (!page.isEmpty() && used + height(group) > pageHeight) {
                pages.add(page);
                page = new ArrayList<>();
                used = 0;
            }
            page.addAll(group);
            used += height(group) + group.getLast().gap();
            i = end + 1;
        }
        if (!page.isEmpty() || pages.isEmpty()) pages.add(page);
        return pages;
    }

    /** Height without the last gap. */
    public static int height(List<? extends Block> blocks) {
        int height = 0;
        for (Block b : blocks) height += b.height() + b.gap();
        return blocks.isEmpty() ? 0 : height - blocks.getLast().gap();
    }

    private PageFlow() {}
}
