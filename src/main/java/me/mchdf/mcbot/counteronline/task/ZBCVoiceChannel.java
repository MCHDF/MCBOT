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
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.Role;
import net.dv8tion.jda.api.entities.channel.concrete.VoiceChannel;

public class ZBCVoiceChannel {

    // ID: 1034729185412915232
    // DAY_OF_WEEK 1,7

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
        LOGGER.info("첫 실행 스케쥴 일시: " + date.from(cal.toInstant()));

        TimerTask task = new TimerTask() {
            @Override
            public void run() {
                Date now = new Date();
                SimpleDateFormat dateFormat = new SimpleDateFormat("u");
                String dayOfWeek = dateFormat.format(now);
                Guild guild = Main.bot.getGuildById(Config.ZBC_GUILD_ID);
                VoiceChannel vChannel = guild.getVoiceChannelById("1034729185412915232");
                Role verification_Role = guild.getRoleById("702154112808124440");
                LOGGER.info(dateFormat.format(date));
                LOGGER.info(now.toString());
                if(dayOfWeek.equals("6") || dayOfWeek.equals("7")) {
                    LOGGER.info("음성채널 권한 조정 완료 (주말 접속 허용)" + dayOfWeek);
                } else {
                    LOGGER.info("음성채널 권한 조정 완료 (주말 접속 불가)" + dayOfWeek);
                }
            }
        };
        timer.schedule(task, date.from(cal.toInstant()), TimeUnit.MICROSECONDS.convert(1, TimeUnit.DAYS));
    }
    
}
