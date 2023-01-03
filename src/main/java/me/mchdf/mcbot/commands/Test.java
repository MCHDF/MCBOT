package me.mchdf.mcbot.commands;

import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.events.interaction.component.ButtonInteractionEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import net.dv8tion.jda.api.interactions.components.buttons.Button;

public class Test extends ListenerAdapter {

    @Override
    public void onSlashCommandInteraction(SlashCommandInteractionEvent event) {
        if(event.getName().equals("test")) {
            event.replyEmbeds(new EmbedBuilder().setTitle("확인중").build()).addActionRow(
                Button.secondary("btn:test1", "1"),
                Button.secondary("btn:test2", "2")
            ).setEphemeral(true).queue();
        }
    }

    @Override
    public void onButtonInteraction(ButtonInteractionEvent event) {
        switch (event.getComponent().getId()) {
            case "btn:test1":
                event.editMessage("확인 완료").setComponents().queue();
                break;
            default:
                break;
        }
    }
    
}
