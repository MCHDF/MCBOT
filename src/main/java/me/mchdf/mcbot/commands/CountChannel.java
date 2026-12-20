package me.mchdf.mcbot.commands;

import me.mchdf.mcbot.database.SQLDataSource;
import me.mchdf.mcbot.guild.GuildData;
import me.mchdf.mcbot.guild.GuildDataManager;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.components.actionrow.ActionRow;
import net.dv8tion.jda.api.components.buttons.Button;
import net.dv8tion.jda.api.components.label.Label;
import net.dv8tion.jda.api.components.selections.EntitySelectMenu;
import net.dv8tion.jda.api.components.textinput.TextInput;
import net.dv8tion.jda.api.components.textinput.TextInputStyle;
import net.dv8tion.jda.api.entities.MessageEmbed;
import net.dv8tion.jda.api.entities.channel.ChannelType;
import net.dv8tion.jda.api.entities.channel.concrete.VoiceChannel;
import net.dv8tion.jda.api.entities.emoji.Emoji;
import net.dv8tion.jda.api.events.interaction.ModalInteractionEvent;
import net.dv8tion.jda.api.events.interaction.component.EntitySelectInteractionEvent;

import net.dv8tion.jda.api.modals.Modal;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.events.interaction.component.ButtonInteractionEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;

import java.awt.*;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.time.Instant;

public class CountChannel extends ListenerAdapter {

    private static final Logger LOGGER = LoggerFactory.getLogger(CountChannel.class);

    final String MODAL_CHANGE_TITLE = "modal:count_change_title";
    final String INPUT_CHANNEL_TITLE = "input:count_channel_title";
    EntitySelectMenu menu = EntitySelectMenu.create("etmenu:count_channel_select", EntitySelectMenu.SelectTarget.CHANNEL)
            .setChannelTypes(ChannelType.VOICE).setPlaceholder("Select VoiceChannel").setMaxValues(1).build();

    @Override
    public void onSlashCommandInteraction(SlashCommandInteractionEvent event) {
        if (!event.getName().equals("countch-manager")) {
            return;
        }

        if (event.getGuild() == null || GuildDataManager.getData().fromGuild(event.getGuild()) == null) {
            event.reply("서버 정보를 불러오지 못했어요. 잠시 후 다시 시도해 주세요.").setEphemeral(true).queue();
            return;
        }

        switch (event.getOption("option").getAsString()) {
            case "countch_set" -> onCountChannelSetting(event);
            case "countch_check" -> onCountChannelCheck(event);
            case "countch_delete" -> onCountChannelDelete(event);
            case "countch_change_name" -> onCountChannelChangeName(event);
            case "countch_change_channel" -> onCountChannelChangeChannel(event);
        }
    }

    @Override
    public void onButtonInteraction(ButtonInteractionEvent event) {
        switch (event.getComponentId()) {
            case "btn:count_change_yes" -> event.editMessageEmbeds(
                    new EmbedBuilder()
                            .setTitle("카운트 채널 변경")
                            .setDescription("아래의 목록에서 채널을 지정해주세요!")
                            .setColor(Color.YELLOW)
                            .setTimestamp(Instant.now())
                            .build())
                    .setComponents(ActionRow.of(menu)).queue();
            case "btn:count_change_no" -> event.editMessageEmbeds(
                    new EmbedBuilder()
                            .setTitle("실행 취소")
                            .setDescription("채널 설정을 취소하였습니다.")
                            .setColor(Color.RED)
                            .build())
                    .setComponents().queue();
        }
    }

    @Override
    public void onEntitySelectInteraction(EntitySelectInteractionEvent event) {
        if (event.getComponentId().equals("etmenu:count_channel_select")) {
            LOGGER.info(event.getValues().get(0).getId());
            VoiceChannel channel = event.getGuild().getVoiceChannelById(event.getValues().get(0).getId());
            GuildData data = GuildDataManager.getData().fromGuild(event.getGuild().getId());
            if (channel == null || data == null) {
                event.reply("채널을 찾을 수 없습니다. 다시 시도해주세요.").setEphemeral(true).queue();
                return;
            }
            if (data.hasCountChannel()) {
                data.setCountChannel(channel);
                data.setMemberCountActivate(true);
                data.updateCountChannelName(event.getGuild().getMemberCount());
                event.editMessageEmbeds(
                        new EmbedBuilder()
                                .setTitle("채널 변경 완료")
                                .setDescription("카운트 채널 변경이 완료되었습니다.")
                                .setColor(Color.GREEN)
                                .setTimestamp(Instant.now())
                                .addField("[ Channel ]", "<#" + channel.getId() + "> (" + channel.getId() + ")", true)
                                .build())
                        .setComponents().queue();
            } else {
                String chName = GuildData.DEFAULT_COUNT_CHANNEL_TITLE;
                try (
                    final Connection connection = SQLDataSource.getConnection();
                    PreparedStatement create = connection.prepareStatement("INSERT INTO guild_count_member VALUES (?,?,?,?);")
                ) {
                    create.setString(1, data.getID());
                    create.setString(2, channel.getId());
                    create.setString(3, chName);
                    create.setBoolean(4, true);
                    create.executeUpdate();
                } catch (Exception e) {
                    LOGGER.error("카운트 채널 저장 실패 (guild {})", data.getID(), e);
                    event.reply("카운트 채널을 저장하지 못했습니다. 잠시 후 다시 시도해주세요.").setEphemeral(true).queue();
                    return;
                }
                data.setCountChannel(channel);
                data.setCountChannelTitle(chName);
                data.setMemberCountActivate(true);
                data.updateCountChannelName(event.getGuild().getMemberCount());
                event.editMessageEmbeds(
                        new EmbedBuilder()
                                .setTitle("채널 지정 완료")
                                .setDescription("카운트 채널 지정이 완료되었습니다.")
                                .setColor(Color.GREEN)
                                .setTimestamp(Instant.now())
                                .addField("[ Channel ]", channel.getAsMention() + " (" + channel.getId() + ")", true)
                                .build())
                        .setComponents().queue();
            }
        }
    }

    public void onCountChannelSetting(SlashCommandInteractionEvent event) {
        GuildData data = GuildDataManager.getData().fromGuild(event.getGuild());
        if (data.hasCountChannel()) {
            event.replyEmbeds(
                    new EmbedBuilder()
                            .setDescription("이미 멤버 카운트 채널이 존재하는 것 같습니다.\n\n재설정 하시겠습니까?")
                            .addField("[ Channel ]", "<#" + data.getCountChannelID() + ">", true)
                            .setColor(Color.YELLOW)
                            .build())
                    .addComponents(
                            ActionRow.of(
                                    Button.success("btn:count_change_yes", "채널 변경").withEmoji(Emoji.fromUnicode("🔄")),
                                    Button.danger("btn:count_change_no", "취소"))
                            )
                    .setEphemeral(true).queue();
        } else {
            event.replyEmbeds(
                new EmbedBuilder()
                    .setTitle("멤버 카운트 채널 설정")
                    .setDescription("아래의 메뉴에서 멤버 카운트를 표시할 채널(음성)을 선택하거나, 새로 만들 수 있습니다.")
                    .addField("[ 새로 만드는 경우 ]", "채널을 새로 만드는 경우, 해당 채널의 @everyone 권한이 임의로 설정됩니다.", true)
                    .setColor(Color.GREEN)
                    .setTimestamp(Instant.now())
                    .build()
                )
                .addComponents(ActionRow.of(menu)).setEphemeral(true).queue();
        }
    }

    public void onCountChannelChangeChannel(SlashCommandInteractionEvent event) {
        GuildData data = GuildDataManager.getData().fromGuild(event.getGuild());
        if (data == null || !data.hasCountChannel()) {
            onCountChannelSetting(event);
            return;
        }
        event.replyEmbeds(
                new EmbedBuilder()
                        .setTitle("카운트 채널 변경")
                        .setDescription("아래의 목록에서 채널을 지정해주세요!")
                        .setColor(Color.YELLOW)
                        .setTimestamp(Instant.now())
                        .build())
                .addComponents(ActionRow.of(menu)).setEphemeral(true).queue();
    }

    public void onCountChannelCheck(SlashCommandInteractionEvent event) {
        EmbedBuilder embed = new EmbedBuilder();
        GuildData data = GuildDataManager.getData().fromGuild(event.getGuild());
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
        GuildData data = GuildDataManager.getData().fromGuild(event.getGuild());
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
                    .setTitle("오류")
                    .setDescription("멤버 카운트 채널이 존재하지 않습니다.")
                    .setTimestamp(Instant.now())
                    .setColor(Color.RED)
                    .build();
            event.replyEmbeds(embed.build()).setEphemeral(true).queue();
        }
    }

    public void onCountChannelChangeName(SlashCommandInteractionEvent event) {
        GuildData data = GuildDataManager.getData().fromGuild(event.getGuild());
        TextInput input = TextInput.create(INPUT_CHANNEL_TITLE, TextInputStyle.SHORT)
                .setPlaceholder("변경할 채널 이름")
                .setRequired(true)
                .setMaxLength(GuildData.MAX_COUNT_CHANNEL_TITLE_LENGTH)
                .setPlaceholder("ex) 유저 수 : ").build();
        Modal.Builder builder = Modal.create(MODAL_CHANGE_TITLE, "멤버 카운트 채널 이름 변경")
                .addComponents(Label.of("이름 수정", input));
        if (data.hasCountChannel()) {
            event.replyModal(builder.build()).queue();
        } else {
            MessageEmbed embed = new EmbedBuilder()
                    .setTitle("오류")
                    .setDescription("멤버 카운트 채널이 존재하지 않습니다.\n\n멤버 카운트 채널을 먼저 설정해주세요.")
                    .setTimestamp(Instant.now())
                    .setColor(Color.RED)
                    .build();
            event.replyEmbeds(embed).setEphemeral(true).queue();
        }

    }

    @Override
    public void onModalInteraction(ModalInteractionEvent event) {
        if (event.getModalId().equals("modal:count_change_title")) {
            String title = event.getValue(INPUT_CHANNEL_TITLE).getAsString().strip();
            GuildData data = GuildDataManager.getData().fromGuild(event.getGuild());
            VoiceChannel vChannel = data != null ? data.getCountChannel() : null;
            if (vChannel == null) {
                event.reply("멤버 카운트 채널이 존재하지 않습니다.\n\n멤버 카운트 채널을 먼저 설정해주세요.").setEphemeral(true).queue();
                return;
            }
            data.setCountChannelTitle(title);
            MessageEmbed embed = new EmbedBuilder()
                    .setTitle("멤버 카운트 채널 이름 변경")
                    .setDescription("채널 이름이 성공적으로 변경되었습니다.")
                    .addField("[ Channel ]", "<#" + vChannel.getId() + ">", true)
                    .setTimestamp(Instant.now())
                    .setColor(Color.GREEN)
                    .build();
            event.replyEmbeds(embed).setEphemeral(true).queue();
            data.updateCountChannelName(event.getGuild().getMemberCount());
            LOGGER.debug("멤버 카운트 채널 이름 변경됨. G:" + event.getGuild().getId() + ", V:" + vChannel.getId() + ", T:'" + title
                    + "'");
        }
    }
}
