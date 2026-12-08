package me.mchdf.mcbot.xp;

import me.mchdf.mcbot.database.SQLDataSource;
import me.mchdf.mcbot.users.UserData;
import me.mchdf.mcbot.users.UserDataManager;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.entities.MessageEmbed;
import net.dv8tion.jda.api.entities.User;
import net.dv8tion.jda.api.hooks.ListenerAdapter;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.geom.Ellipse2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.net.URI;
import java.security.NoSuchAlgorithmException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

public class XPManager extends ListenerAdapter {

    public static MessageEmbed getMCXPRanking(User user) {
        try (
                final Connection connection = SQLDataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement("SELECT row_number() over (ORDER BY level DESC, xp DESC) as num, id, name, level, xp From users;")
        ) {
            ResultSet list = statement.executeQuery();
            EmbedBuilder builder = new EmbedBuilder();
            builder
                    .setTitle("MCBOT XP Ranking")
                    .setDescription("상위 10명의 랭킹을 표시합니다.")
                    .setColor(Color.CYAN);
            for (int i = 1; i < 11; i++) {
                list.next();
                String name = list.getString("name");
                int level = list.getInt("level");
                int xp = list.getInt("xp");
                builder.addField(i + ". [ Lv. " + level + " " + name + " ]", xp + " / " + (level * 300), true);
            }

            return builder.build();
        } catch (Exception e) {
            e.printStackTrace();
        }
        return null;
    }

    public static File getUserXPRank(Member member) {
        User user = member.getUser();
        UserData data = UserDataManager.getData().fromUser(user);

        int level = data.getLevel();
        int xp = data.getXP();
        Color c = new Color(24, 24, 24, 75);
        BufferedImage image = new BufferedImage(1000, 333, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        graphics.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        Font nanum = new Font(Font.SANS_SERIF, Font.PLAIN, 12);

        // BackGround
        graphics.setColor(Color.decode("#181818"));
        graphics.fillRect(0, 0, 1000, 333);
        
        graphics.setColor(c);
        graphics.fillRect(21, 21, 952, 288);
        // XP Bar
        graphics.setColor(Color.decode("#282828"));
        graphics.fillRect(310, 216, 600, 65);
        graphics.setColor(Color.decode("#4d4d4d"));
        graphics.setStroke(new BasicStroke(5f));
        graphics.drawRect(310, 216, 600, 65);
        int bar = (int) ((100.0 / (level * 300)) * xp) * 6;
        graphics.setColor(Color.decode("#4d4d4d"));
        graphics.fillRect(310, 216, bar, 65);

        graphics.setFont(nanum.deriveFont(30f));
        graphics.setColor(Color.decode("#FFFFFF"));
        float n = ((float) xp / (level * 300) * 100);
        String text = xp + " / " + (level * 300) + " XP (" + Math.round(n) + "%)";
        int x = 600 - graphics.getFontMetrics().stringWidth(text) / 2;
        graphics.drawString(text, x, 260);

        graphics.setColor(Color.decode("#FFFFFF"));
        graphics.drawString(user.getGlobalName(), 310, 120);

        graphics.setFont(nanum.deriveFont(50f));
        graphics.drawString("Lv." + level, 308, 180);

        // Grade
        graphics.setFont(nanum.deriveFont(30f));
        graphics.drawString("Rank", 680, 60);

        try (
                final Connection connection = SQLDataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement("SELECT row_number() over (ORDER BY level DESC, xp DESC) as num, id, name, level, xp From users;")
        ) {

            graphics.setFont(nanum.deriveFont(80f));

            statement.setString(1, user.getId());
            ResultSet rs = statement.executeQuery();
            String id = user.getId();
            int rank = 1;
            while (rs.next()) {
                String disID = rs.getString("id");
                if (!disID.equals(id)) {
                    rank++;
                } else {
                    break;
                }
            }

            String rankStr;
            String color;
            if (rank == 1) {
                rankStr = rank + "st";
                color = "#c6a15b";
            } else if (rank == 2) {
                rankStr = rank + "nd";
                color = "#848c8e";
            } else if (rank == 3) {
                rankStr = rank + "rd";
                color = "#b2675e";
            } else {
                rankStr = rank + "th";
                color = "#e6e8e6";
            }
            graphics.setColor(Color.decode(color));
            graphics.drawString("#" + rankStr, 770, 95);

            if (user.getAvatar() != null) {

                BufferedImage avatar = ImageIO.read(new File(new URI(user.getAvatar().getUrl(1024))));
                Shape clip = new Ellipse2D.Double(45, 40, 245, 245);
                Image tmp = avatar.getScaledInstance(245, 245, Image.SCALE_SMOOTH);
                graphics.setClip(clip);
                graphics.drawImage(tmp, 45, 40, null);
            }

            graphics.setClip(null);

            int cX = 255;
            int cY = 246;
            int oSize = 61;
            int oRadius = oSize / 2;

            int oX = cX - oRadius;
            int oY = cY - oRadius;

            graphics.setColor(Color.decode("#181818"));

            graphics.fillOval(oX, oY, oSize, oSize);

            oSize = 50;
            oRadius = oSize / 2;

            oX = cX - oRadius;
            oY = cY - oRadius;

            switch (member.getOnlineStatus()) {
                case ONLINE -> {
                    graphics.setColor(Color.decode("#53cd57"));
                    graphics.fillOval(oX, oY, oSize, oSize);
                }
                case IDLE -> {
                    graphics.setColor(Color.decode("#ffcc00"));
                    graphics.fillOval(oX, oY, oSize, oSize);
                }
                case DO_NOT_DISTURB -> {
                    graphics.setColor(Color.decode("#ff5656"));
                    graphics.fillOval(oX, oY, oSize, oSize);
                }
                case INVISIBLE, OFFLINE, UNKNOWN -> {
                    graphics.setColor(Color.decode("#a9a9a9"));
                    Stroke stroke = new BasicStroke(7);
                    graphics.setStroke(stroke);
                    graphics.drawOval(oX, oY, oSize, oSize);
                }
            }

            File file = new File("xp_rank_" + user.getId() + ".png");
            ImageIO.write(image, "png", file);
            graphics.dispose();
            return file;
        } catch (Exception e) {
            e.printStackTrace();
        }
        return null;
    }

    public static void checkLevelUP(String author_id) {
        if (UserDataManager.getData().contains(author_id)) {
            UserData userData = UserDataManager.getData().fromUser(author_id);
            try {
                userData.addXP();
                if ((userData.getLevel() * 300) <= userData.getXP()) {
                    userData.setXP(userData.getXP() - (userData.getLevel() * 300));
                    userData.addLevel();
                }
            } catch (NoSuchAlgorithmException e) {
                throw new RuntimeException(e);
            }
        }
    }
}
