package me.mchdf.mcbot.counteronline;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import me.mchdf.mcbot.database.query.Ticket;
import net.dv8tion.jda.api.events.thread.GenericThreadEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;

public class GenericThread extends ListenerAdapter {

    private static final Logger LOGGER = LoggerFactory.getLogger(GenericThread.class);

    @Override
    public void onGenericThread(GenericThreadEvent event) {

        if (Ticket.hasTicketThreadByThreadId(event.getThread().getId())) {
            LOGGER.info(event.toString());
        }
    }
}
