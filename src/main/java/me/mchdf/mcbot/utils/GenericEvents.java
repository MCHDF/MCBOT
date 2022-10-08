package me.mchdf.mcbot.utils;

import net.dv8tion.jda.api.events.GenericEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import org.jetbrains.annotations.NotNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class GenericEvents extends ListenerAdapter {

    private static final Logger LOGGER = LoggerFactory.getLogger(GenericEvents.class);

    @Override
    public void onGenericEvent(@NotNull GenericEvent event) {
        LOGGER.info(event.toString());
    }
}
