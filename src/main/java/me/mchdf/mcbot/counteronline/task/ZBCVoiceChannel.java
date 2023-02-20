package me.mchdf.mcbot.counteronline.task;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Timer;
import java.util.TimerTask;
import java.util.concurrent.TimeUnit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import me.mchdf.mcbot.Main;
import me.mchdf.mcbot.utils.Config;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.Role;
import net.dv8tion.jda.api.entities.channel.concrete.VoiceChannel;

public class ZBCVoiceChannel {

    // ID: 1034729185412915232

    private static final Logger LOGGER = LoggerFactory.getLogger(ZBCVoiceChannel.class);

    public void run() {
        Timer timer = new Timer(true);
        Calendar cal = Calendar.getInstance();
        Date date = new Date();

        cal.setTime(date);
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        cal.add(Calendar.DATE, 1);

        LOGGER.info("Starting Voice Channel Connect Manager!");
        LOGGER.info("첫 실행 스케쥴 일시: " + Date.from(cal.toInstant()));

        TimerTask task = new TimerTask() {
            @Override
            public void run() {
                Date now = new Date();
                SimpleDateFormat dateFormat = new SimpleDateFormat("u");
                String dayOfWeek = dateFormat.format(now);
                /*
                Guild guild = Main.bot.getGuildById(Config.ZBC_GUILD_ID);
                VoiceChannel vChannel = guild.getVoiceChannelById("1034729185412915232");
                Role verification_Role = guild.getRoleById("702154112808124440");
                 */
                LOGGER.info(dateFormat.format(date));
                LOGGER.info(now.toString());
                String day = 
                switch (dayOfWeek) {
                    case "1" -> "월요일";
                    case "2" -> "화요일";
                    case "3" -> "수요일";
                    case "4" -> "목요일";
                    case "5" -> "금요일";
                    case "6" -> "토요일";
                    case "7" -> "일요일";
                    default -> "";
                };
                if(dayOfWeek.equals("5") || dayOfWeek.equals("6") || dayOfWeek.equals("7")) {
                    // vChannel.getManager().putRolePermissionOverride(verification_Role.getIdLong(), EnumSet.of(Permission.VOICE_CONNECT, Permission.VOICE_SPEAK), null);
                    // vChannel.getManager().setUserLimit(0);
                    Main.owner.openPrivateChannel().flatMap(ch -> ch.sendMessageEmbeds(
                        new EmbedBuilder()
                        .setTitle("CounterOnline VoiceChannel Opener")
                        .setDescription("음성채널의 권한이 조정되었습니다.")
                        .addField("[ OPEN ]", "⭕️", true)
                        .addField("[ Date ]", now.toString(), true)
                        .build()
                    )).queue();
                    LOGGER.info("음성채널 권한 조정 완료 (접속 허용)" + dayOfWeek + day);
                } else {
                    // vChannel.getManager().putRolePermissionOverride(verification_Role.getIdLong(), null, EnumSet.of(Permission.VOICE_CONNECT, Permission.VOICE_SPEAK));
                    // vChannel.getManager().setUserLimit(1);
                    Main.owner.openPrivateChannel().flatMap(ch -> ch.sendMessageEmbeds(
                        new EmbedBuilder()
                        .setTitle("CounterOnline VoiceChannel Opener")
                        .setDescription("음성채널의 권한이 조정되었습니다.")
                        .addField("[ OPEN ]", "❌", true)
                        .addField("[ Date ]", now.toString(), true)
                        .build()
                    )).queue();
                    LOGGER.info("음성채널 권한 조정 완료 (접속 불가)" + dayOfWeek + day);
                }
            }
        };
        timer.schedule(task, Date.from(cal.toInstant()), TimeUnit.MICROSECONDS.convert(1, TimeUnit.DAYS));
    }
}
