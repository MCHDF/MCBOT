package me.mchdf.mcbot.slash;

import java.awt.Color;
import java.time.Instant;

import org.jetbrains.annotations.NotNull;

import me.mchdf.mcbot.utils.Alert;
import me.mchdf.mcbot.guild.GuildData;
import me.mchdf.mcbot.guild.GuildManager;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.Permission;
import net.dv8tion.jda.api.entities.MessageEmbed;
import net.dv8tion.jda.api.entities.channel.concrete.VoiceChannel;
import net.dv8tion.jda.api.entities.emoji.Emoji;
import net.dv8tion.jda.api.events.interaction.ModalInteractionEvent;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.events.interaction.component.ButtonInteractionEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import net.dv8tion.jda.api.interactions.components.ActionRow;
import net.dv8tion.jda.api.interactions.components.buttons.Button;
import net.dv8tion.jda.api.interactions.components.text.TextInput;
import net.dv8tion.jda.api.interactions.components.text.TextInputStyle;
import net.dv8tion.jda.api.interactions.modals.Modal;

public class CountChTitle extends ListenerAdapter {

    @Override
    public void onSlashCommandInteraction(@NotNull SlashCommandInteractionEvent event) {
        if (event.getName().equals("countname")) {
            GuildData data = GuildManager.getData().getGuildData(event.getGuild());

            if (!event.getMember().hasPermission(Permission.ADMINISTRATOR)) {
                event.reply(Alert.REQUIRE_ADMINISTRATOR).setEphemeral(true).queue();
                return;
            }
            if (!data.hasCountChannel()) {
                event.reply("기능을 사용하기 전에, 카운트 채널을 먼저 지정해주세요! `!카운트`").setEphemeral(true).queue();
                return;
            }

            MessageEmbed main = new EmbedBuilder()
            .setTitle("카운트채널 이름 커스터마이징")
            .setDescription("해당 작업은 카운트 채널의 이름을 자기 입맛대로 커스터마이징하는 작업입니다.\n\nex) `멤버 수 : ` -> `유저 수 : `\n\n(마지막 띄어쓰기까지 포함합니다!)")
            .setColor(Color.GREEN)
            .setTimestamp(Instant.now())
            .setFooter("Contact - MCHDF#9999")
            .build();

            event.replyEmbeds(main).addActionRow(
                Button.success("count_title", "이름 변경을 진행할게요!").withEmoji(Emoji.fromUnicode("🔄")),
                Button.secondary("count_title_cacnel", "emoji").withEmoji(Emoji.fromUnicode("🤔"))
            ).queue();
        }
    }

    @Override
    public void onButtonInteraction(@NotNull ButtonInteractionEvent event) {
        if (event.getComponentId().equals("count_title")) {
            event.getMessage().delete().queue();
            TextInput title = TextInput.create("count_title", "Count Channel Title", TextInputStyle.SHORT)
            .setRequiredRange(3, 10)
            .setPlaceholder("카운트 채널에 들어갈 이름을 작성해주세요!")
            .build();

            Modal modal = Modal.create("count_title_modal", "키운트 채널 이름 변경하기")
            .addActionRows(ActionRow.of(title))
            .build();

            event.replyModal(modal).queue();
            return;
        } else if (event.getComponentId().equals("count_title_cancel")) {
            event.getMessage().delete().queue();
            event.reply("카운트 채널 이름 커스터마이징을 중단합니다.").setEphemeral(true).queue();
            return;
        }
    }

    @Override
    public void onModalInteraction(@NotNull ModalInteractionEvent event) {
        if(!event.getModalId().equals("count_title_modal")) {
            return;
        }

        String title = event.getValue("count_title").getAsString();

        GuildData data = GuildManager.getData().getGuildData(event.getGuild());

        data.setCountChannelTitle(title);
        VoiceChannel countCh = data.getCountChannel();
        countCh.getManager().setName(data.getCountChannelTitle() + data.getMemberCount()).queue();
        event.reply("카운트 채널 이름 변경이 완료되었어요!").setEphemeral(true).queue();
    }
}
