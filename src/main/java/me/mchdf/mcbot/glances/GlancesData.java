package me.mchdf.mcbot.glances;

import java.text.DecimalFormat;

public class GlancesData {

    public static class CPU {
        private int cpucore = 0;
        private double idle = 0;
        private double total = 0;

        public String getCPUTotal() {
            return String.format("%.1f", total) + "%";
        }

        public String getCPUIdle() {
            return String.format("%.1f", idle) + "%";
        }

        public int getCPUCore() {
            return cpucore;
        }

        @Override
        public String toString() {
            return "CPU { \"core\" : \"" + cpucore + "\", \"idle\" : \"" + idle + "\", \"total : \"" + total + "\" }";
        }
    }

    public static class Memory {

        private long total, used, free;
        private double percent;

        public String getMemPercent() {
            return String.format("%.1f", percent) + "%";
        }

        public String getMemTotal() {
            return longToSize(total);
        }

        public String getMemUsed() {
            return longToSize(used);
        }

        public String getMemFree() {
            return longToSize(free);
        }

        @Override
        public String toString() {
            return "Memory { \"percent\":\"" + percent + "\", \"total\":\"" + total + "\", \"used\":\"" + used + "\", \"free\":\"" + free + "\" }";
        }

        public String longToSize(long size) {
            if(size <= 0) return "0";
            final String[] units = new String[] { "B", "kB", "MB", "GB", "TB" };
            int digitGroups = (int) (Math.log10(size)/Math.log10(1024));
            return new DecimalFormat("#,##0.#").format(size/Math.pow(1024, digitGroups)) + " " + units[digitGroups];
        }
    }
    
}