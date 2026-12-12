package com.teenkung.packforge.paging.internal.mc26_3.diagnostics;

import com.teenkung.packforge.paging.internal.mc26_3.atlas.AtlasPageSnapshot;

import java.util.Collection;
import java.util.Locale;

public final class AtlasSummaryFormatter {

    public String format(Collection<AtlasPageSnapshot> snapshots) {
        StringBuilder output = new StringBuilder("ResourcePack Unbounded atlas result\n");
        output.append("family sprites pages dimensions mip estMiB mode\n");
        snapshots.stream()
                .sorted(java.util.Comparator.comparing(snapshot -> snapshot.family().id()))
                .forEach(snapshot -> output.append(String.format(
                        Locale.ROOT,
                        "%s %d %d %s %d %.1f %s%n",
                        snapshot.family().id(),
                        snapshot.logicalSprites().size(),
                        snapshot.pages().size(),
                        snapshot.pages().stream()
                                .map(page -> page.width() + "x" + page.height())
                                .collect(java.util.stream.Collectors.joining(",")),
                        snapshot.page(0).preparations().mipLevel(),
                        snapshot.estimatedBytes() / 1024.0 / 1024.0,
                        snapshot.qualityDecision()
                )));
        return output.toString();
    }
}
