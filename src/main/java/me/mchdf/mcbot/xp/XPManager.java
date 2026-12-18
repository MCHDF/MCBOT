package me.mchdf.mcbot.xp;

import me.mchdf.mcbot.database.SQLDataSource;
import me.mchdf.mcbot.database.query.DsUser;
import me.mchdf.mcbot.users.UserData;
import me.mchdf.mcbot.users.UserDataManager;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.OnlineStatus;
import net.dv8tion.jda.api.entities.MessageEmbed;
import net.dv8tion.jda.api.entities.User;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.geom.Ellipse2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.concurrent.TimeUnit;

public class XPManager extends ListenerAdapter {

    private static final Logger LOGGER = LoggerFactory.getLogger(XPManager.class);

    /** 다음 레벨까지 필요한 XP */
    public static int requiredXP(int level) {
        return Math.max(1, level) * 300;
    }

    /** 유저 데이터를 가져오고, 없으면 새로 만들어 DB에도 등록한다. */
    public static UserData userData(User user) {
        UserDataManager manager = UserDataManager.getData();
        if (!manager.contains(user)) {
            manager.addUser(user);
            DsUser.initNewUser(user);
        }
        return manager.fromUser(user);
    }

    /** 상위 10명 랭킹. DB 조회에 실패하면 null */
    public static @Nullable MessageEmbed getMCXPRanking() {
        try (
                final Connection connection = SQLDataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement("SELECT name, level, xp FROM users ORDER BY level DESC, xp DESC, id LIMIT 10;");
                ResultSet list = statement.executeQuery()
        ) {
            EmbedBuilder builder = new EmbedBuilder();
            builder
                    .setTitle("MCBOT XP Ranking")
                    .setDescription("상위 10명의 랭킹을 표시합니다.")
                    .setColor(Color.CYAN);
            int i = 1;
            while (list.next()) {
                String name = list.getString("name");
                int level = list.getInt("level");
                int xp = list.getInt("xp");
                builder.addField(i + ". [ Lv. " + level + " " + name + " ]", xp + " / " + requiredXP(level), true);
                i++;
            }
            if (i == 1) {
                builder.setDescription("아직 랭킹에 표시할 유저가 없습니다.");
            }

            return builder.build();
        } catch (Exception e) {
            LOGGER.error("XP 랭킹 조회 실패", e);
        }
        return null;
    }

    /** 현재 레벨·XP 기준 순위 (DB 조회 실패 시 -1) */
    private static int rankOf(int level, int xp) {
        try (
                final Connection connection = SQLDataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement("SELECT COUNT(*) + 1 FROM users WHERE level > ? OR (level = ? AND xp > ?);")
        ) {
            statement.setInt(1, level);
            statement.setInt(2, level);
            statement.setInt(3, xp);
            try (ResultSet rs = statement.executeQuery()) {
                return rs.next() ? rs.getInt(1) : -1;
            }
        } catch (Exception e) {
            LOGGER.error("XP 순위 조회 실패", e);
        }
        return -1;
    }

    private static BufferedImage downloadAvatar(User user) {
        try (InputStream in = user.getEffectiveAvatar().download(256).get(5, TimeUnit.SECONDS)) {
            return ImageIO.read(in);
        } catch (Exception e) {
            LOGGER.warn("XP 카드용 아바타를 불러오지 못함: user={}", user.getId(), e);
            return null;
        }
    }

    /**
     * XP 카드 이미지를 PNG로 만든다. 아바타 다운로드와 DB 조회로 몇 초가 걸릴 수 있으므로 이벤트 스레드 밖에서 호출한다.
     * 유저 데이터는 스레드에 안전하지 않으므로, 호출하는 쪽이 이벤트 스레드에서 읽은 레벨과 XP를 넘긴다.
     *
     * @return PNG 바이트, 실패하면 null
     */
    public static @Nullable byte[] renderRankCard(User user, int userLevel, int xp, OnlineStatus status) {
        int level = Math.max(1, userLevel);
        int required = requiredXP(level);
        Color c = new Color(24, 24, 24, 75);
        BufferedImage image = new BufferedImage(1000, 333, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        try {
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
            int bar = Math.max(0, Math.min(600, (int) (600.0 * xp / required)));
            graphics.setColor(Color.decode("#4d4d4d"));
            graphics.fillRect(310, 216, bar, 65);

            graphics.setFont(nanum.deriveFont(30f));
            graphics.setColor(Color.decode("#FFFFFF"));
            String text = xp + " / " + required + " XP (" + Math.round(100f * xp / required) + "%)";
            int x = 600 - graphics.getFontMetrics().stringWidth(text) / 2;
            graphics.drawString(text, x, 260);

            graphics.setColor(Color.decode("#FFFFFF"));
            graphics.drawString(user.getEffectiveName(), 310, 120);

            graphics.setFont(nanum.deriveFont(50f));
            graphics.drawString("Lv." + level, 308, 180);

            // Grade
            graphics.setFont(nanum.deriveFont(30f));
            graphics.drawString("Rank", 680, 60);

            graphics.setFont(nanum.deriveFont(80f));
            int rank = rankOf(level, xp);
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
                rankStr = rank > 0 ? rank + "th" : "?";
                color = "#e6e8e6";
            }
            graphics.setColor(Color.decode(color));
            graphics.drawString("#" + rankStr, 770, 95);

            BufferedImage avatar = downloadAvatar(user);
            if (avatar != null) {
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

            switch (status) {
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
                default -> {
                    graphics.setColor(Color.decode("#a9a9a9"));
                    Stroke stroke = new BasicStroke(7);
                    graphics.setStroke(stroke);
                    graphics.drawOval(oX, oY, oSize, oSize);
                }
            }

            ByteArrayOutputStream out = new ByteArrayOutputStream();
            ImageIO.write(image, "png", out);
            return out.toByteArray();
        } catch (Exception e) {
            LOGGER.error("XP 카드 생성 실패: user={}", user.getId(), e);
        } finally {
            graphics.dispose();
        }
        return null;
    }

    /** 채팅 XP를 지급하고 레벨업을 확인한다. */
    public static void addChatXP(String author_id) {
        UserData userData = UserDataManager.getData().fromUser(author_id);
        if (userData == null) {
            return;
        }
        userData.addXP();
        checkLevelUP(author_id);
    }

    /** XP가 필요량을 넘었으면 레벨을 올린다. XP를 지급하지는 않는다. */
    public static void checkLevelUP(String author_id) {
        UserData userData = UserDataManager.getData().fromUser(author_id);
        if (userData == null) {
            return;
        }
        if (userData.getLevel() < 1) {
            userData.setLevel(1);
        }
        while (requiredXP(userData.getLevel()) <= userData.getXP()) {
            userData.setXP(userData.getXP() - requiredXP(userData.getLevel()));
            userData.addLevel();
        }
    }
}
