package me.mchdf.mcbot.commands;

import java.awt.Color;
import java.time.Instant;

import me.mchdf.mcbot.guild.GuildData;
import me.mchdf.mcbot.guild.GuildDataManager;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.entities.MessageEmbed;
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;
import net.dv8tion.jda.api.entities.emoji.Emoji;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.events.interaction.component.ButtonInteractionEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import net.dv8tion.jda.api.interactions.components.buttons.Button;
import org.jetbrains.annotations.NotNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class LogCh extends ListenerAdapter {

    private static final Logger LOGGER = LoggerFactory.getLogger(LogCh.class);

    @Override
    public void onSlashCommandInteraction(@NotNull SlashCommandInteractionEvent event) {

        if (!event.getName().equals("set-log")) {
            return;
        }

        EmbedBuilder log_main = new EmbedBuilder()
                .setTitle("로그 설정 메인")
                .setColor(Color.CYAN)
                .setTimestamp(Instant.now())
                .setFooter("Powered By MCBOT");
        GuildData guildData = GuildDataManager.getData().getGuildData(event.getGuild());

        if (guildData.setEntryLogChannel() == null) {
            log_main
                    .setDescription("현재 보고있는 채널을 로그 채널로 설정하는 작업이에요!\n로그 채널은 아래 설명된 작업을 수행하도록 설정될거에요!\n\n작업을 시작하려면 아래의 버튼을 눌러주세요!")
                    .addField("[ 멤버 입/퇴장 로그 ]", "서버에 입장하거나 퇴장하는 유저들이 어떤분들인지 알려드려요.", true)
                    .addField("[ 메시지 삭제/수정 로그 ]", "서버에 올라온 메시지가 삭제 혹은 수정되었을때 어떤 메시지였는지 알려드려요.\n(해당 기능은 개발중이며, 삭제와 수정을 개별로 선택할 수 있게끔 할거에요!)", true);

            event.replyEmbeds(log_main.build()).setActionRow(
                    Button.success("set_logCh", "작업을 시작할게요!").withEmoji(Emoji.fromUnicode("😄")),
                    Button.secondary("logCh_cancel", "조금만 더 생각해볼게요..").withEmoji(Emoji.fromUnicode("🤔"))
            ).setEphemeral(true).queue();
        } else {
            TextChannel channel = guildData.setEntryLogChannel();
            log_main
                    .setDescription("현재 서버에 이미 로그 채널이 지정되어있어요.\n변경을 원하거나 삭제를 원하시면 아래의 버튼을 눌러 진행해주세요!")
                    .addField("[ 채널 ]", channel.getAsMention(), true)
                    .addField("[ ID ]", channel.getId(), true);
            event.replyEmbeds(log_main.build()).setActionRow(
                    Button.secondary("set_logCh", "채널을 이곳으로 변경할게요!").withEmoji(Emoji.fromUnicode("🔄")),
                    Button.danger("del_logCh", "로그 채널을 비활성화 할게요.").withEmoji(Emoji.fromUnicode("❌")),
                    Button.secondary("logCh_cancel", "조금만 더 생각해볼게요..").withEmoji(Emoji.fromUnicode("🤔"))
            ).setEphemeral(true).queue();
        }
    }

    @Override
    public void onButtonInteraction(ButtonInteractionEvent event) {
        if (!event.isFromGuild()) {
            return;
        }
        switch (event.getComponentId()) {
            case "set_logCh":
                event.getMessage().delete().queue();
                setLogChannelMain(event);
                break;
            case "del_logCh":
                event.getMessage().delete().queue();
                deleteLogChannelMain(event);
                break;
            case "log_yes":
                event.getMessage().delete().queue();
                setLogChannelConfirm(event);
                break;
            case "log_no":
                event.getMessage().delete().queue();
                cancelLogChannelConfirm(event);
                break;
            case "del_yes":
                event.getMessage().delete().queue();
                deleteLogChannelConfirm(event);
                break;
            case "del_no":
                event.getMessage().delete().queue();
                deleteLogChannelCancel(event);
            case "logCh_cancel":
                event.getMessage().delete().queue();
                cancelLogChannelConfirm(event);
                break;
        }
    }

    public void setLogChannelMain(ButtonInteractionEvent event) {
        MessageEmbed embed = new EmbedBuilder()
                .setTitle("로그 채널 지정")
                .setColor(Color.CYAN)
                .setAuthor(event.getUser().getName(), event.getUser().getAvatarUrl(), event.getUser().getAvatarUrl())
                .setTimestamp(Instant.now())
                .setDescription("현재 채널을 로그 채널로 지정하시겠어요?\n" + "로그 채널로 지정하면 아래 설명된 로그들을 띄워드릴게요!")
                .addField("[ 멤버 입/퇴장 로그 ]", "서버에 입장하거나 퇴장하는 유저들이 어떤분들인지 알려드려요.", true)
                .addField("[ 메시지 삭제/수정 로그 ]", "서버에 올라온 메시지가 삭제 혹은 수정되었을때 어떤 메시지였는지 알려드려요.\n(해당 기능은 개발중이며, 삭제와 수정을 개별로 선택할 수 있게끔 할거에요!)", true)
                .setFooter("Powered By MCBOT").build();
        event.editMessageEmbeds(embed).setActionRow(
                Button.success("log_yes", "네! 로그 채널로 설정할게요!").withEmoji(Emoji.fromUnicode("👍")),
                Button.danger("log_no", "아니요..조금만 더 생각해볼게요.").withEmoji(Emoji.fromUnicode("🤔"))
        ).queue();
    }

    public void setLogChannelConfirm(ButtonInteractionEvent event) {
        GuildData guildData = GuildDataManager.getData().getGuildData(event.getGuild());
        guildData.setEntryLogChannel(event.getChannel().getId());
        LOGGER.info("로그 채널이 활성화됨 (" + event.getChannel().getId() + ")");

        MessageEmbed confirm = new EmbedBuilder()
                .setDescription("로그 채널 설정이 완료되었어요!")
                .setColor(Color.GREEN)
                .setTimestamp(Instant.now()).build();
        event.editMessageEmbeds(confirm).queue();

        if (guildData.hasEntryLogChannel()) {
            TextChannel channel = guildData.setEntryLogChannel();
            MessageEmbed check = new EmbedBuilder()
                    .setTitle("로그 채널 확인!")
                    .setColor(Color.GREEN)
                    .setTimestamp(Instant.now())
                    .setDescription("현재 채널이 로그 채널로 지정되었다는 것을 확인하는 메시지에요!\n이 메시지가 잘 보인다면 정상적으로 로그 채널 지정이 완료된것입니다!")
                    .build();
            channel.sendMessageEmbeds(check).queue();
        }
    }

    public void cancelLogChannelConfirm(ButtonInteractionEvent event) {
        event.editMessage("로그 채널 관리 명령을 중단하였습니다.").queue();
    }

    public void deleteLogChannelMain(ButtonInteractionEvent event) {
        GuildData guildData = GuildDataManager.getData().getGuildData(event.getGuild());
        EmbedBuilder embed = new EmbedBuilder()
                .setTitle("로그 채널 삭제")
                .setColor(Color.RED)
                .setTimestamp(Instant.now());
        if (!guildData.hasEntryLogChannel()) {
            embed.setDescription("해당 서버는 로그 채널이 존재하지 않습니다.");
            event.editMessageEmbeds(embed.build()).queue();
        } else {
            embed.setDescription("현재 서버에서 지정해둔 로그 채널을 제 기억 속에서 삭제시켜요!\n다시 지정해주시지 않는 한, 로그는 더이상 띄우지 않을거에요!\n\n현재 서버에 대한 로그 채널을 삭제할까요?");
            event.editMessageEmbeds(embed.build()).setActionRow(
                    Button.danger("del_yes", "네! 다음에 다시 만나요~").withEmoji(Emoji.fromUnicode("👋")),
                    Button.secondary("del_no", "역시 아닌것 같아요...").withEmoji(Emoji.fromUnicode("😕"))
            ).queue();
        }
    }

    public void deleteLogChannelConfirm(ButtonInteractionEvent event) {
        GuildData guildData = GuildDataManager.getData().getGuildData(event.getGuild());
        guildData.removeEntryLogChannel();
        event.getChannel().sendMessage("로그 채널 정보를 삭제하였어요! 더이상 로그를 띄우지 않을게요.").queue();
        event.editMessage("로그 채널 정보를 삭제하였어요! 더이상 로그를 띄우지 않을게요.").queue();
        LOGGER.info("로그 채널이 비활성화됨 (" + event.getChannel().getId() + ")");
    }

    public void deleteLogChannelCancel(ButtonInteractionEvent event) {
        event.editMessage("로그 채널 삭제 명령을 중단하였습니다.").queue();
    }
}
