package com.carerelay.util;

import java.util.ArrayList;
import java.util.List;

public final class TextDiffUtil {
    public enum DiffType {
        UNCHANGED, ADDED, REMOVED
    }

    public record DiffLine(DiffType type, String text) {
    }

    public record SectionDiff(String sectionName, boolean changed, List<DiffLine> lines) {
    }

    private TextDiffUtil() {
    }

    public static SectionDiff diffSection(String sectionName, String before, String after) {
        String safeBefore = before == null ? "" : before.stripTrailing();
        String safeAfter = after == null ? "" : after.stripTrailing();
        if (safeBefore.equals(safeAfter)) {
            List<DiffLine> lines = new ArrayList<>();
            if (!safeAfter.isEmpty()) {
                for (String line : safeAfter.split("\\R", -1)) {
                    lines.add(new DiffLine(DiffType.UNCHANGED, line));
                }
            }
            return new SectionDiff(sectionName, false, lines);
        }

        String[] a = safeBefore.isEmpty() ? new String[0] : safeBefore.split("\\R", -1);
        String[] b = safeAfter.isEmpty() ? new String[0] : safeAfter.split("\\R", -1);

        int m = a.length;
        int n = b.length;
        int[][] dp = new int[m + 1][n + 1];
        for (int i = m - 1; i >= 0; i--) {
            for (int j = n - 1; j >= 0; j--) {
                if (a[i].equals(b[j])) {
                    dp[i][j] = dp[i + 1][j + 1] + 1;
                } else {
                    dp[i][j] = Math.max(dp[i + 1][j], dp[i][j + 1]);
                }
            }
        }

        List<DiffLine> result = new ArrayList<>();
        int i = 0;
        int j = 0;
        while (i < m && j < n) {
            if (a[i].equals(b[j])) {
                result.add(new DiffLine(DiffType.UNCHANGED, a[i]));
                i++;
                j++;
            } else if (dp[i + 1][j] >= dp[i][j + 1]) {
                result.add(new DiffLine(DiffType.REMOVED, a[i]));
                i++;
            } else {
                result.add(new DiffLine(DiffType.ADDED, b[j]));
                j++;
            }
        }
        while (i < m) {
            result.add(new DiffLine(DiffType.REMOVED, a[i++]));
        }
        while (j < n) {
            result.add(new DiffLine(DiffType.ADDED, b[j++]));
        }

        return new SectionDiff(sectionName, true, result);
    }
}
