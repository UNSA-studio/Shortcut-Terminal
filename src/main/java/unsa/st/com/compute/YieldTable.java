package unsa.st.com.compute;
import unsa.st.com.config.STConfig;

import java.util.Locale;
import java.util.Random;

/**
 * 光刻良品率表：目标等级 → 满级率。失败降级（降1级×70% / 降2级×30%，保底 L1）。
 * 一片逻辑晶圆在光刻机中切出一批 10 颗 CPU，逐颗独立掷骰。
 * 品质越高不良品越多——L9 目标下仅约 22% 满级。
 */
public final class YieldTable {
    private YieldTable() {}

    /** 一片晶圆产出的 CPU 数量。 */
    public static final int BATCH_SIZE = 10;

    /** 每个目标等级的满级率（百分比 0-100）。索引 = 等级。 */
    private static final int[] FULL_YIELD_PCT = {0, 100, 92, 86, 80, 72, 62, 50, 36, 22};

    /** 目标等级的满级率。 */
    public static int fullYieldPercent(int targetLevel) {
        if (targetLevel < 1 || targetLevel > 9) return 0;
        return switch (targetLevel) {
            case 2 -> STConfig.server(STConfig.YIELD_L2);
            case 3 -> STConfig.server(STConfig.YIELD_L3);
            case 4 -> STConfig.server(STConfig.YIELD_L4);
            case 5 -> STConfig.server(STConfig.YIELD_L5);
            case 6 -> STConfig.server(STConfig.YIELD_L6);
            case 7 -> STConfig.server(STConfig.YIELD_L7);
            case 8 -> STConfig.server(STConfig.YIELD_L8);
            case 9 -> STConfig.server(STConfig.YIELD_L9);
            default -> 100;
        };
    }

    /** 单颗 CPU 质检：返回实际等级（≤ 目标）。 */
    public static int rollDie(int targetLevel, Random random) {
        int level = Math.max(1, Math.min(9, targetLevel));
        if (level == 1 || random.nextInt(100) < fullYieldPercent(level)) return level;
        // One quality assessment per die. Re-testing in a loop incorrectly cascaded an L9 down to L1.
        return Math.max(1, level - ((STConfig.server(STConfig.ONE_LEVEL_DOWNGRADE_PERCENT) == 70 ? random.nextInt(10) < 7 : random.nextInt(100) < STConfig.server(STConfig.ONE_LEVEL_DOWNGRADE_PERCENT)) ? 1 : 2));
    }

    /** 一批的质检结果（长度 BATCH_SIZE 的等级数组）。 */
    public static int[] rollBatch(int targetLevel, Random random) {
        int[] result = new int[STConfig.server(STConfig.BATCH_SIZE)];
        for (int i = 0; i < result.length; i++) result[i] = rollDie(targetLevel, random);
        return result;
    }

    /** 批次结果的摘要（供 GUI/终端显示）。 */
    public static String batchSummary(int targetLevel, int[] batch) {
        int[] counts = new int[10];
        for (int l : batch) counts[l]++;
        StringBuilder sb = new StringBuilder(String.format(Locale.ROOT,
                "Lithography run (target L%d):", targetLevel));
        boolean first = true;
        for (int l = 9; l >= 1; l--) {
            if (counts[l] > 0) {
                sb.append(first ? "" : ",").append(" L").append(l).append("x").append(counts[l]);
                first = false;
            }
        }
        return sb.toString();
    }
}