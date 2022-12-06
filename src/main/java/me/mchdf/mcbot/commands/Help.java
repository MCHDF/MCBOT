package me.mchdf.mcbot.commands;

import java.awt.Color;
import java.time.Instant;

import me.mchdf.mcbot.Main;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.entities.emoji.Emoji;
import net.dv8tion.jda.api.events.interaction.component.ButtonInteractionEvent;
import net.dv8tion.jda.api.events.message.MessageReceivedEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import net.dv8tion.jda.api.interactions.components.buttons.Button;

public class Help extends ListenerAdapter {

    /*
     * Slash 전환
     * 간략화?
     */

    private static final String HELP_PRIMARY = "HELP_PRIMARY";
    private static final String HELP_FUN = "HELP_FUN";
    private static final String HELP_UTIL = "HELP_UTIL";
    private static final String HELP_MAIN = "HELP_MAIN";
    private static final Button PRIMARY = Button.secondary(HELP_PRIMARY, "일반").withEmoji(Emoji.fromUnicode("😀"));
    private static final Button FUN = Button.secondary(HELP_FUN, "유머").withEmoji(Emoji.fromUnicode("🕹"));
    private static final Button UTIL = Button.secondary(HELP_UTIL, "관리").withEmoji(Emoji.fromUnicode("⚙️"));
    private static final Button MAIN = Button.secondary(HELP_MAIN, "메인으로").withEmoji(Emoji.fromUnicode("↩️"));

    private static String contact;
    private static String thumbnail;

    private EmbedBuilder help = new EmbedBuilder();

    private EmbedBuilder primary_help = new EmbedBuilder();

    private EmbedBuilder fun_help = new EmbedBuilder();

    private EmbedBuilder util_help = new EmbedBuilder();

    @Override
    public void onMessageReceived(MessageReceivedEvent event) {
        if (!event.isFromGuild()) {
            return;
        }

        if (event.getMessage().getContentDisplay().equals("!help")) {
            contact = "Contact - " + Main.owner.getAsTag();
            thumbnail = Main.bot.getSelfUser().getAvatarUrl();
            help
                .setTitle("명령어 도움말")
                .setColor(Color.CYAN)
                .setFooter(contact)
                .setThumbnail(thumbnail)
                .setTimestamp(Instant.now())
                .setDescription("명령어 유형별로 도움말을 정리해보았어요!\n아래에서 도움말이 필요한 유형을 선택해주세요!\n\n")
                .addField("일반\n———————", "```여러분들이 일반적으로 사용할만한 명령어를 모아봤어요!```", true)
                .addField("유머\n———————", "```여러분들과 같이 놀기위한 명령어들이 모여있어요!```", true)
                .addField("관리 도구\n———————", "```서버 관리자들이 사용할만한 명령어를 모아뒀어요!\n이 명령어들은 `관리자` 권한을 요구하고있어요!```", true);
            primary_help
                .setTitle("일반 명령어 도움말")
                .setColor(Color.CYAN)
                .setFooter(contact)
                .setThumbnail(thumbnail)
                .setTimestamp(Instant.now())
                .setDescription("일반적으로 사용하는 명령어를 주로 모아봤어요!\n - [옵션]\n - <필수>")
                .addField("About\n———————", "```MCBOT에 대해 간단한 정보를 표시합니다!\n사용법: /about```",true)
                .addField("Ping\n———————", "```MCBOT과 Discord 서버간의 거리를 표시합니다. (짧을수록 빠른거에요!)\n사용법: !ping, !핑```", true)
                .addField("User Info\n———————", "```자기 자신 혹은 멘션한 유저의 간단한 정보를 불러옵니다.\n사용법: !user [멘션], !유저 [멘션]```", true);
            fun_help
                .setTitle("유머 명령어 도움말")
                .setColor(Color.CYAN)
                .setFooter(contact)
                .setThumbnail(thumbnail)
                .setTimestamp(Instant.now())
                .setDescription("저와 같이 간단한 오락을 즐겨봐요~!\n - [옵션]\n - <필수>")
                .addField("Love\n———————", "```MCBOT이 유저분들을 얼마나 사랑하는지 알려줍니다!\n사용법: !love```", true)
                .addField("XP\n———————", "```MCBOT XP 서비스를 이용하여 누가 제일 많이 채팅하는지 겨뤄봐요! (XP 카드는 매 1분마다 갱신됩니다.)\n사용법: !xp```", true);
            util_help
                .setTitle("유틸리티 명령어 도움말")
                .setColor(Color.CYAN)
                .setFooter(contact)
                .setThumbnail(thumbnail)
                .setTimestamp(Instant.now())
                .setDescription("서버를 관리하는데 유용한 명령어들을 알려드릴게요!\n - [옵션]\n - <필수>")
                .addField("Chat Cleaner\n———————", "```입력한 숫자만큼의 메시지들을 지웁니다.!\n사용법: !clear <number(1~100)>```", true)
                .addField("Member Count\n———————", "```현재 서버의 멤버 수를 사시 및 갱신합니다. (음성 채널을 준비해주세요!)\n사용법: !카운트```", true)
                .addField("Logging\n———————", "```유저 입퇴장과 추후 업데이트될 기능들의 로그를 올려드립니다. (채팅 채널을 준비해주세요!)\n사용법: !로그```", true)
                .addField("Message Logging\n———————", "```채널에 올라오는 메시지들이 삭제/수정되었을때 로그를 올려드립니다. (채팅 채널을 준비해주세요!)\n사용법: !메시지로그```", true);

            event.getChannel().sendMessageEmbeds(help.build()).setActionRow(
                PRIMARY, FUN, UTIL
            ).queue();
        }
    }

    @Override
    public void onButtonInteraction(ButtonInteractionEvent event) {
        switch (event.getComponentId()) {
            case HELP_PRIMARY:
                event.getMessage().delete().queue();
                this.showHelpPrimary(event);
                break;
            case HELP_FUN:
                event.getMessage().delete().queue();
                this.showHelpFun(event);
                break;
            case HELP_UTIL:
                event.getMessage().delete().queue();
                this.showHelpUtil(event);
                break;
            case HELP_MAIN:
                event.getMessage().delete().queue();
                this.showHelpMain(event);
                break;
            default:
                break;
        }
    }

    public void showHelpPrimary(ButtonInteractionEvent event) {
        primary_help.setTimestamp(Instant.now());
        event.getChannel().sendMessageEmbeds(primary_help.build()).setActionRow(
            FUN, UTIL, MAIN
        ).queue();
    }

    public void showHelpFun(ButtonInteractionEvent event) {
        fun_help.setTimestamp(Instant.now());
        event.getChannel().sendMessageEmbeds(fun_help.build()).setActionRow(
            PRIMARY, UTIL, MAIN
        ).queue();
    }

    public void showHelpUtil(ButtonInteractionEvent event) {
        util_help.setTimestamp(Instant.now());
        event.getChannel().sendMessageEmbeds(util_help.build()).setActionRow(
            PRIMARY, FUN, MAIN
        ).queue();
    }

    public void showHelpMain(ButtonInteractionEvent event) {
        help.setTimestamp(Instant.now());
        event.getChannel().sendMessageEmbeds(help.build()).setActionRow(
            PRIMARY, FUN, UTIL
        ).queue();
    }
}
