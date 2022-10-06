package me.mchdf.mcbot;

import net.dv8tion.jda.api.OnlineStatus;
import net.dv8tion.jda.api.events.ReadyEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class ReadyTest extends ListenerAdapter {

    private static final Logger LOGGER = LoggerFactory.getLogger(ReadyTest.class);

    @Override
    public void onReady(ReadyEvent event) {
        LOGGER.info(event.getJDA().getSelfUser().getAsTag() + " 준비 완료");
        event.getJDA().getPresence().setStatus(OnlineStatus.ONLINE);
    }
}
