package me.mchdf.mcbot.commands;

import java.awt.Color;

import me.mchdf.mcbot.guild.GuildData;
import me.mchdf.mcbot.guild.GuildManager;
import net.dv8tion.jda.api.entities.channel.concrete.VoiceChannel;
import org.jetbrains.annotations.NotNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import me.mchdf.mcbot.utils.Alert;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.Permission;
import net.dv8tion.jda.api.entities.emoji.Emoji;
import net.dv8tion.jda.api.entities.MessageEmbed;
import net.dv8tion.jda.api.events.interaction.component.ButtonInteractionEvent;
import net.dv8tion.jda.api.events.interaction.component.SelectMenuInteractionEvent;
import net.dv8tion.jda.api.events.message.MessageReceivedEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import net.dv8tion.jda.api.interactions.components.buttons.Button;
import net.dv8tion.jda.api.interactions.components.selections.SelectMenu;

public class CountCh extends ListenerAdapter {

    private static final Logger LOGGER = LoggerFactory.getLogger(CountCh.class);

    @Override
    public void onMessageReceived(@NotNull MessageReceivedEvent event) {
        if (event.isFromThread() || !event.isFromGuild()) {
            return;
        }

        if (event.getMessage().getContentDisplay().equals("!카운트")) {

            if (!event.getMember().hasPermission(Permission.ADMINISTRATOR)) {
                event.getChannel().sendMessage(Alert.REQUIRE_ADMINISTRATOR).queue();
                return;
            }

            EmbedBuilder main = new EmbedBuilder()
                    .setTitle("멤버 수 카운트 설정 메인")
                    .setColor(Color.WHITE);

            GuildData guildData = GuildManager.getData().getGuildData(event.getGuild());
            if (guildData.getCountChannel() == null) {
                main.setDescription("이 설정은 서버의 멤버 수를 카운트하는 채널을 지정하는 작업을 수행합니다.\n"
                        + "작업을 수행하기 전에 카운트 채널로 지정할 `음성 채널`이 준비되어있는지 확인해주세요!\n\n"
                        + "준비가 완료되었다면 시작을 눌러주세요!");
                event.getChannel().sendMessageEmbeds(main.build()).setActionRow(
                    Button.primary("count_start", "시작할게요!").withEmoji(Emoji.fromUnicode("💡")),
                    Button.secondary("count_exit", "조금만 더 생각해볼게요..").withEmoji(Emoji.fromUnicode("🤔")))
                .queue();
            } else {
                VoiceChannel channel = guildData.getCountChannel();
                main
                    .setDescription("현재 서버에는 이미 카운트 채널이 지정되어있어요!\n변경을 원하시면 아래의 시작 버튼을 눌러주세요.")
                    .addField("[ 카테고리 ]", channel.getParentCategory().getName(), true)
                    .addField("[ 채널 ]", "<#" + channel.getId() + ">", true)
                    .addField("[ ID ]", channel.getParentCategoryId(), true);
                event.getChannel().sendMessageEmbeds(main.build()).setActionRow(
                    Button.primary("count_start", "변경할래요!").withEmoji(Emoji.fromUnicode("💡")),
                    Button.secondary("count_del", "삭제할게요..").withEmoji(Emoji.fromUnicode("🚮")),
                    Button.secondary("count_exit", "조금만 더 생각해볼게요...").withEmoji(Emoji.fromUnicode("🤔"))
                ).queue();
            }
        }
    }


    @Override
    public void onButtonInteraction(@NotNull ButtonInteractionEvent event) {
        switch (event.getComponentId()) {
            case "count_start":
                event.getMessage().delete().queue();
                startSetting(event);
                break;
            case "count_exit":
                event.getMessage().delete().queue();
                cancelSetting(event);
                break;
            case "count_del":
                event.getMessage().delete().queue();
                deleteCountChannel(event);
            default:
                break;
        }
    }

    public void startSetting(ButtonInteractionEvent event) {
        if (!event.getMember().hasPermission(Permission.ADMINISTRATOR)) {
            event.getChannel().sendMessage(Alert.REQUIRE_ADMINISTRATOR).queue();
            return;
        }

        MessageEmbed embed = new EmbedBuilder()
                .setTitle("멤버 카운트 채널 설정")
                .setDescription("현재 서버에서 제가 볼 수 있는 모든 음성 채널을 불러왔습니다!\n"
                        + "아래의 메뉴에서 멤버 카운트 채널로 사용할 음성 채널을 골라주세요!")
                .setColor(Color.WHITE)
                .build();

        SelectMenu.Builder vChMenu = SelectMenu.create("menu:countCh").setPlaceholder("카운트 표시를 원하는 채널을 선택해주세요!")
                .setRequiredRange(1, 1);
        for (VoiceChannel vChannel : event.getGuild().getVoiceChannels()) {
            vChMenu.addOption(vChannel.getName(), vChannel.getId());
        }

        event.getChannel().sendMessageEmbeds(embed).setActionRow(vChMenu.build()).queue();
    }

    public void cancelSetting(ButtonInteractionEvent event) {
        if (!event.getMember().hasPermission(Permission.ADMINISTRATOR)) {
            event.getChannel().sendMessage(Alert.REQUIRE_ADMINISTRATOR).queue();
            return;
        }

        event.getChannel().sendMessage("멤버 카운트 채널 설정 작업을 중단합니다..").queue();
    }

    public void deleteCountChannel(ButtonInteractionEvent event) {
        if (!event.getMember().hasPermission(Permission.ADMINISTRATOR)) {
            event.getChannel().sendMessage(Alert.REQUIRE_ADMINISTRATOR).queue();
            return;
        }

        GuildData guildData = GuildManager.getData().getGuildData(event.getGuild());
        guildData.removeCountChannel();
        event.getChannel().sendMessage("카운트를 성공적으로 비활성화 하였어요!").queue();
        LOGGER.info("'" + event.getGuild().getName() + "' 길드에서 멤버 카운트 채널을 비활성화함");
    }

    @Override
    public void onSelectMenuInteraction(SelectMenuInteractionEvent event) {
        if (!event.getComponent().getId().equals("menu:countCh")) {
            return;
        }

        if (!event.getMember().hasPermission(Permission.ADMINISTRATOR)) {
            event.getChannel().sendMessage(Alert.REQUIRE_ADMINISTRATOR).queue();
            return;
        }

        if (event.getGuild().getVoiceChannels().contains(event.getGuild().getVoiceChannelById(event.getValues().get(0)))) {
            event.getMessage().delete().queue();
            VoiceChannel vChannel = event.getGuild().getVoiceChannelById(event.getValues().get(0));

            MessageEmbed embed = new EmbedBuilder()
                    .setTitle("멤버 카운트 채널 지정완료")
                    .setColor(Color.CYAN)
                    .setDescription("선택하신 채널이 멤버를 카운트하는데 사용될거에요!")
                    .addField("[ 이름 ]", vChannel.getName(), true)
                    .addField("[ ID ]", vChannel.getId(), true)
                    .addField("[ 카테고리 ]", vChannel.getParentCategory().getName(), true)
                    .setFooter("Powered By MCHDF")
                    .build();
            event.getChannel().sendMessageEmbeds(embed).queue();
            int members = event.getGuild().getMemberCount();
            GuildData guildData = GuildManager.getData().getGuildData(event.getGuild());
            guildData.setCountChannel(vChannel);
            guildData.setMemberCount(members);
            LOGGER.info("'" + event.getGuild().getName() + "' 길드에서 멤버 카운트 채널을 활성화 함 (" + vChannel.getId() + ")");
            vChannel.getManager().setName("멤버 수 : " + members).queue();
        }
    }
}
