package me.mchdf.mcbot.commands;

import me.mchdf.mcbot.guild.GuildData;
import me.mchdf.mcbot.guild.GuildManager;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.entities.MessageEmbed;
import net.dv8tion.jda.api.entities.channel.ChannelType;
import net.dv8tion.jda.api.entities.channel.concrete.VoiceChannel;
import net.dv8tion.jda.api.entities.emoji.Emoji;
import net.dv8tion.jda.api.events.interaction.ModalInteractionEvent;
import net.dv8tion.jda.api.interactions.components.buttons.Button;
import net.dv8tion.jda.api.interactions.components.selections.EntitySelectMenu;
import net.dv8tion.jda.api.interactions.components.selections.EntitySelectMenu.SelectTarget;
import net.dv8tion.jda.api.interactions.components.text.TextInput;
import net.dv8tion.jda.api.interactions.components.text.TextInputStyle;
import net.dv8tion.jda.api.interactions.modals.Modal;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.events.interaction.component.ButtonInteractionEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;

import java.awt.*;
import java.time.Instant;

public class CountChannel extends ListenerAdapter {

    private static final Logger LOGGER = LoggerFactory.getLogger(CountChannel.class);
    
    final String MODAL_CHANGE_ID = "modal:count_change_channel";
    final String MODAL_CHANGE_TITLE = "modal:count_change_title";
    final String MODAL_SET_CHANNEL = "modal:count_set_channel";

    final String INPUT_CHANNEL_ID = "input:count_channel_id";
    final String INPUT_CHANNEL_TITLE = "input:count_channel_title";

    @Override
    public void onSlashCommandInteraction(SlashCommandInteractionEvent event) {
        if (!event.getName().equals("카운트채널")) {
            return;
        }

        switch (event.getOption("countch_choice").getAsString()) {
            case "countch_set" -> onCountChannelSetting(event);
            case "countch_check" -> onCountChannelCheck(event);
            case "countch_delete" -> onCountChannelDelete(event);
            case "countch_change_channel" -> onCountChannelChange(event);
            case "countch_change_name" -> onCountChannelChangeName(event);
            default -> onCountChannelCheck(event);
        }
    }

    @Override
    public void onButtonInteraction(ButtonInteractionEvent event) {
        switch (event.getComponent().getId()) {
            case "btn:count_change_yes":
                
                break;
            case "btn:count_change_no":
                event.editMessageEmbeds(
                    new EmbedBuilder()
                        .setTitle("실행 취소")
                        .setDescription("채널 설정을 취소하였습니다.")
                        .setColor(Color.RED)
                        .build()
                ).queue();
                break;
        }
    }

    public void onCountChannelSetting(SlashCommandInteractionEvent event) {
        GuildData data = GuildManager.getData().getGuildData(event.getGuild());
        EntitySelectMenu menu = EntitySelectMenu.create("etmenu:count_channel_select", SelectTarget.CHANNEL).setChannelTypes(ChannelType.VOICE).setPlaceholder("Select VoiceChannel").setMaxValues(1).build();
        MessageEmbed embed = new EmbedBuilder()
                .setTitle("멤버 카운트 채널 설정")
                .setDescription("아래의 메뉴에서 멤버 카운트를 표시할 채널(음성)을 선택하거나, 새로 만들 수 있습니다.")
                .addField("[ 새로 만드는 경우 ]", "채널을 새로 만드는 경우, 해당 채널의 @everyone 권한이 임의로 설정됩니다.", true)
                .setColor(Color.GREEN)
                .setTimestamp(Instant.now())
                .build();
        MessageEmbed embed2 = new EmbedBuilder()
                .setDescription("이미 멤버 카운트 채널이 존재하는 것 같습니다.\n\n재설정 하시겠습니까?")
                .addField("[ Channel ]", "<#" + data.getCountChannelID() + ">", true)
                .setColor(Color.YELLOW)
                .build();
        if (data.hasCountChannel()) {
            event.replyEmbeds(embed2).addActionRow(
                    Button.success("btn:count_change_yes", "채널 변경").withEmoji(Emoji.fromUnicode("🔄")).withDisabled(true),
                    Button.danger("btn:count_change_no", "취소")
            ).setEphemeral(true).queue();
        } else {
            event.replyEmbeds(embed).addActionRow(menu).setEphemeral(true).queue();
        }
    }

    public void onCountChannelCheck(SlashCommandInteractionEvent event) {
        EmbedBuilder embed = new EmbedBuilder();
        GuildData data = GuildManager.getData().getGuildData(event.getGuild());
        embed
                .setTitle("Member Counting")
                .setTimestamp(Instant.now());
        if (data.hasCountChannel()) {
            embed
                    .addField("[ Channel ]", "<#" + data.getCountChannelID() + ">", true)
                    .addField("[ Activate ]", String.valueOf(data.isMemberCountActivate()), true)
                    .setColor(Color.GREEN);
            event.replyEmbeds(embed.build()).setEphemeral(true).queue();
        } else {
            embed
                    .setDescription("현재 채널이 존재하지 않습니다.")
                    .setColor(Color.RED);
            event.replyEmbeds(embed.build()).setEphemeral(true).queue();
        }
    }

    public void onCountChannelDelete(SlashCommandInteractionEvent event) {
        GuildData data = GuildManager.getData().getGuildData(event.getGuild());
        EmbedBuilder embed = new EmbedBuilder();
        embed.setTitle("Member Counting Channel Delete")
                .setTimestamp(Instant.now());

        if (data.hasCountChannel()) {
            data.removeCountChannel();
            data.setMemberCountActivate(false);
            embed
                    .setColor(Color.RED)
                    .setDescription("채널 삭제 및 비활성화가 완료되었습니다.");
            event.replyEmbeds(embed.build()).setEphemeral(true).queue();
        } else {
            embed
                    .setColor(Color.YELLOW)
                    .setDescription("멤버 카운트 채널이 존재하지 않습니다.");
            event.replyEmbeds(embed.build()).setEphemeral(true).queue();
        }

    }

    public void onCountChannelChange(SlashCommandInteractionEvent event) {
        GuildData data = GuildManager.getData().getGuildData(event.getGuild());
        TextInput input = TextInput.create(INPUT_CHANNEL_ID, "변경할 채널 ID", TextInputStyle.SHORT)
                .setRequired(true)
                .setPlaceholder("ex) 970000000000000902").build();
        Modal.Builder builder = Modal.create(MODAL_CHANGE_ID, "멤버 카운트 채널 변경")
                .addActionRow(input);
        if (data.hasCountChannel()) {
            event.replyModal(builder.build()).queue();
        } else {
            MessageEmbed embed = new EmbedBuilder()
                    .setTitle("오류")
                    .setDescription("멤버 카운트 채널이 존재하지 않습니다.")
                    .setTimestamp(Instant.now())
                    .setColor(Color.RED)
                    .build();
            event.replyEmbeds(embed).setEphemeral(true).queue();
        }
    }

    public void onCountChannelChangeName(SlashCommandInteractionEvent event) {
        GuildData data = GuildManager.getData().getGuildData(event.getGuild());
        TextInput input = TextInput.create(INPUT_CHANNEL_TITLE, "변경할 채널 이름", TextInputStyle.SHORT)
                .setRequired(true)
                .setPlaceholder("ex) 유저 수 : ").build();
        Modal.Builder builder = Modal.create(MODAL_CHANGE_TITLE, "멤버 카운트 채널 이름 변경")
                .addActionRow(input);
        if(data.hasCountChannel()) {
            event.replyModal(builder.build()).queue();
        } else {
            MessageEmbed embed = new EmbedBuilder()
                    .setTitle("오류")
                    .setDescription("멤버 카운트 채널이 존재하지 않습니다.")
                    .setTimestamp(Instant.now())
                    .setColor(Color.RED)
                    .build();
            event.replyEmbeds(embed).setEphemeral(true).queue();
        }

    }

    @Override
    public void onModalInteraction(ModalInteractionEvent event) {
        switch (event.getModalId()) {
            case "modal:count_change_channel":
                String channel_id = event.getValue(INPUT_CHANNEL_ID).getAsString();
                boolean hasChannel = event.getGuild().getVoiceChannelById(channel_id) != null;
                VoiceChannel channel = event.getGuild().getVoiceChannelById(channel_id);
                if (hasChannel) {
                    MessageEmbed embed = new EmbedBuilder()
                            .setTitle("멤버 카운트 채널변경 완료!")
                            .setDescription("채널 변경이 완료되었습니다.")
                            .setColor(Color.GREEN)
                            .setTimestamp(Instant.now())
                            .addField("[ Channel ]", "<#" + channel.getId() + ">", true)
                            .build();
                    event.replyEmbeds(embed).setEphemeral(true).queue();
                    LOGGER.info("'" + event.getGuild().getName() + "' 의 멤버 카운트 표시 채널이 변경됨");
                } else {
                    MessageEmbed embed = new EmbedBuilder()
                            .setTitle("멤버 카운트 채널변경 실패")
                            .setDescription("채널 변경에 실패하였습니다.\n해당 채널이 존재하는지 다시 한번 확인해주시기 바랍니다.")
                            .setColor(Color.RED)
                            .setTimestamp(Instant.now())
                            .build();
                    event.replyEmbeds(embed).setEphemeral(true).queue();
                    LOGGER.debug("멤버 카운트 채널 변경이 실패함. G:" + event.getGuild().getId() + ", V:" + event.getValue(INPUT_CHANNEL_ID));
                }
                break;
            case "modal:count_change_title":
                String title = event.getValue(INPUT_CHANNEL_TITLE).getAsString().replace("'", "\\'").replace("\"", "\\\"");
                GuildData data = GuildManager.getData().getGuildData(event.getGuild());
                data.setCountChannelTitle(title);
                VoiceChannel vChannel = data.getCountChannel();
                MessageEmbed embed = new EmbedBuilder()
                        .setTitle("멤버 카운트 채널 이름 변경")
                        .setDescription("채널 이름이 성공적으로 변경되었습니다.")
                        .addField("[ Channel ]", "<#" + vChannel.getId() + ">", true)
                        .setTimestamp(Instant.now())
                        .setColor(Color.GREEN)
                        .build();
                event.replyEmbeds(embed).setEphemeral(true).queue();
                LOGGER.debug("멤버 카운트 채널 이름 변경됨. G:" + event.getGuild().getId() + ", V:" + vChannel.getId() + ", T:\'" + title + "\'");
                break;
        }
    }
}
