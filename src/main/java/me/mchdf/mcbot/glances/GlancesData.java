package me.mchdf.mcbot.glances;

import java.text.DecimalFormat;

public class GlancesData {

    public static class CPU {
        private int cpucore;
        private double idle, total;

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
            return "CPU{" +
                    "cpucore=" + cpucore +
                    ", idle=" + idle +
                    ", total=" + total +
                    '}';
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
            return "Memory{" +
                    "total=" + total +
                    ", used=" + used +
                    ", free=" + free +
                    ", percent=" + percent +
                    '}';
        }

        public String longToSize(long size) {
            if(size <= 0) return "0";
            final String[] units = new String[] { "B", "kB", "MB", "GB", "TB" };
            int digitGroups = (int) (Math.log10(size)/Math.log10(1024));
            return new DecimalFormat("#,##0.#").format(size/Math.pow(1024, digitGroups)) + " " + units[digitGroups];
        }
    }

    public static class Load {
        private double min1, min5, min15;

        public double getMin1() {
            return min1;
        }

        public double getMin5() {
            return min5;
        }

        public double getMin15() {
            return min15;
        }

        @Override
        public String toString() {
            return "Load{" +
                    "min1=" + min1 +
                    ", min5=" + min5 +
                    ", min15=" + min15 +
                    '}';
        }
    }

    public static class System {
        private String os_name, hostname, platform, linux_distro, os_version, hr_name;

        public String getOs_version() {
            return os_version;
        }

        public String getOs_name() {
            return os_name;
        }

        public String getHostname() {
            return hostname;
        }

        public String getHr_name() {
            return hr_name;
        }

        public String getLinux_distro() {
            return linux_distro;
        }

        public String getPlatform() {
            return platform;
        }

        @Override
        public String toString() {
            return "System{" +
                    "os_name='" + os_name + '\'' +
                    ", hostname='" + hostname + '\'' +
                    ", platform='" + platform + '\'' +
                    ", linux_distro='" + linux_distro + '\'' +
                    ", os_version='" + os_version + '\'' +
                    ", hr_name='" + hr_name + '\'' +
                    '}';
        }
    }
    
}