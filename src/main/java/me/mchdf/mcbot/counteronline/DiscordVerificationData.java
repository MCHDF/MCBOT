package me.mchdf.mcbot.counteronline;

import java.util.Date;
import java.util.List;

@Deprecated
public class DiscordVerificationData {

    public class MainClass {
        private int status;
        private List<DataClass> data;

        public int getStatus() {
            return status;
        }

        public List<DataClass> getDataClass() {
            return data;
        }

        @Override
        public String toString() {
            return "Discord Verify [status: " + status + ", data: " + data.toString() + "]";
        }
    }

    public static class DataClass {
        private String id, uuid, name;
        private DiscordData discord_data;

        public String getID() {
            return id;
        }

        public String getUUID() {
            return uuid;
        }

        public String getName() {
            return name;
        }

        public DiscordData getDiscordData() {
            return discord_data;
        }

        @Override
        public String toString() {
            return "{id: \"" + id + "\", uuid: \"" + uuid + "\", name: \"" + name + "\", discord_data: " + discord_data.toString() + "}";
        }
    }

    public static class DiscordData {
        private String ID;
        private int PIN;
        private Date RequestDate, VerificateDate;
        private boolean Leave, Force;

        public String getDiscordID() {
            return ID;
        }

        public int getVerificationPIN() {
            return PIN;
        }

        public Date getRequestDate() {
            return RequestDate;
        }

        public Date getVerificateDate() {
            return VerificateDate;
        }

        public boolean isLeave() {
            return Leave;
        }

        public boolean isForce() {
            return Force;
        }

        @Override
        public String toString() {
            return ",{ID: \"" + ID + "\", RequestDate: \"" + RequestDate + "\", VerificateDate: \"" + VerificateDate + "\", Leave: " + Leave + ", Force: " + Force + "}";
        }
    }
}
