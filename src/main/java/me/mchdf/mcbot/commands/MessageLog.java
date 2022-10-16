package me.mchdf.mcbot.commands;

import java.awt.Color;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import me.mchdf.mcbot.utils.Alert;
import me.mchdf.mcbot.guild.GuildData;
import me.mchdf.mcbot.guild.GuildManager;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.Permission;
import net.dv8tion.jda.api.entities.*;
import net.dv8tion.jda.api.entities.channel.concrete.Category;
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;
import net.dv8tion.jda.api.entities.emoji.Emoji;
import net.dv8tion.jda.api.events.interaction.component.ButtonInteractionEvent;
import net.dv8tion.jda.api.events.interaction.component.SelectMenuInteractionEvent;
import net.dv8tion.jda.api.events.message.MessageReceivedEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import net.dv8tion.jda.api.interactions.components.buttons.Button;
import net.dv8tion.jda.api.interactions.components.selections.SelectMenu;
import org.jetbrains.annotations.NotNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class MessageLog extends ListenerAdapter {

    private static final Logger LOGGER = LoggerFactory.getLogger(MessageLog.class);

    @Override
    public void onMessageReceived(@NotNull MessageReceivedEvent event) {
        if(event.isWebhookMessage() || !event.isFromGuild() || event.isFromThread()) {
            return;
        }

        if (event.getMessage().getContentDisplay().equals("!메시지로그")) {
            if (!event.getMember().hasPermission(Permission.ADMINISTRATOR)) {
                event.getChannel().sendMessage(Alert.REQUIRE_ADMINISTRATOR).queue();
                return;
            }

            GuildData data = GuildManager.getData().getGuildData(event.getGuild());
            if (!data.isAllowedCollectMessage()) {
                MessageEmbed embed = new EmbedBuilder().setTitle("메세지 로그 설정").setDescription(
                        "메시지 로그 설정은 길드 내의 모든 메시지를 수집합니다.\n모든 수집 내용은 로깅 이외의 목적으로 사용되지 않습니다.\n메시지 수집 여부는 설정 이후에도 취소가 가능합니다.")
                        .addField("[ 수집 정보 ]",
                                " - 해당 길드의 모든 메시지 (봇,웹훅,스레드 제외)\n - 길드 고유 아이디\n - 메시지 내의 첨부파일 (메시지 삭제 시, 해당 파일 삭제)", false)
                        .setTimestamp(Instant.now()).setColor(Color.YELLOW).build();
                event.getChannel().sendMessageEmbeds(embed)
                        .setActionRow(Button.success("collect_message", "동의"), Button.danger("deny_collect", "취소")).queue();
                return;
            }
    
            EmbedBuilder embed = new EmbedBuilder().setTitle("메시지 로그 설정").setColor(Color.GREEN).setTimestamp(Instant.now())
                    .setFooter("Powered By MCBOT")
                    .setDescription("이 작업은 메시지 삭제 혹은 업데이트에 대한 로그를 띄울 채널을 지정하는 작업이에요!\n"
                            + "`!로그` 명령어를 통해 로그 통합 채널을 지정할 수도 있고, 이 작업으로 따로 지정할 수도 있어요!\n"
                            + "이 작업은 모든 채널을 감지하기 때문에, 다른 사람이 없는 으스스한 곳에서 진행해야할것 같아요...🥷");
            List<Button> rows = new ArrayList<>();
    
            if (data.hasMessageDeleteLogChannel()) {
                embed.addField("[ 메시지 삭제 ]", " - 채널: " + data.getMessageDeleteLogChannel().getAsMention(), true);
            } else {
                embed.addField("[ 메시지 삭제 ]", "메시지 삭제에 대한 로그를 띄울 채널을 관리합니다.", true);
            }
    
            if (data.hasMessageUpdateLogChannel()) {
                embed.addField("[ 메시지 수정 ]", " - 채널: " + data.getMessageUpdateLogChannel().getAsMention(), true);
            } else {
                embed.addField("[ 메시지 수정 ]", "메시지 수정에 대한 로그를 띄울 채널을 관리합니다.", true);
            }
    
            rows.add(Button.success("msg_del", "삭제 로그를 관리할거에요!").withEmoji(Emoji.fromUnicode("📍")));
            rows.add(Button.success("msg_update", "수정 로그를 관리할거에요!").withEmoji(Emoji.fromUnicode("📍")));
            rows.add(Button.success("msg_all", "메시지 로그를 한번에 관리할게요!").withEmoji(Emoji.fromUnicode("📍")));
            event.getChannel().sendMessageEmbeds(embed.build()).setActionRow(rows).queue();   
        }
    }

    public void allowCollectMessage(ButtonInteractionEvent event) {
        if (!event.getMember().hasPermission(Permission.ADMINISTRATOR)) {
            event.getChannel().sendMessage(Alert.REQUIRE_ADMINISTRATOR).queue();
            return;
        }

        GuildData data = GuildManager.getData().getGuildData(event.getGuild());
        data.setAllowCollectMessage();
        event.getChannel().sendMessage("동의 완료! 이제부터 로그 설정이 가능합니다. 한번 더 명령어를 이용해주세요!").queue();
    }

    public void cancelSettingLog(ButtonInteractionEvent event) {
        if (!event.getMember().hasPermission(Permission.ADMINISTRATOR)) {
            event.getChannel().sendMessage(Alert.REQUIRE_ADMINISTRATOR).queue();
            return;
        }

        event.getChannel().sendMessage("메시지 로그 설정을 중단합니다..").queue();
    }

    @Override
    public void onButtonInteraction(@NotNull ButtonInteractionEvent event) {
        if (!event.isFromGuild()) {
            return;
        }
        switch (event.getComponentId()) {
        case "collect_message":
            event.getMessage().delete().queue();
            allowCollectMessage(event);
            break;
        case "deny_collect":
            event.getMessage().delete().queue();
            cancelSettingLog(event);
            break;
        // MessageDelete
        case "msg_del":
            event.getMessage().delete().queue();
            messageDeleteLogSetting(event);
            break;
        case "msg_del_set":
        case "msg_del_change":
            event.getMessage().delete().queue();
            messageDeleteLogSet(event);
            break;
        case "msg_del_del":
            event.getMessage().delete().queue();
            messageDeleteLogDelete(event);
            break;
        case "msg_del_del_confirm":
            event.getMessage().delete().queue();
            messageDeleteLogDeleteConfirm(event);
            break;
        // MessageUpdate
        case "msg_update":
            event.getMessage().delete().queue();
            messageUpdateLog(event);
            break;
        case "msg_update_set":
        case "msg_update_change":
            event.getMessage().delete().queue();
            messageUpdateLogSet(event);
            break;
        case "msg_update_del":
            event.getMessage().delete().queue();
            messageUpdateLogDelete(event);
            break;
        case "msg_update_del_confirm":
            event.getMessage().delete().queue();
            messageUpdateLogDeleteConfirm(event);
            break;
        // Message All
        case "msg_all":
            event.getMessage().delete().queue();
            messageAllLogMain(event);
            break;
        case "set_all":
            event.getMessage().delete().queue();
            messageAllLogSetting(event);
            break;
        case "msg_all_log_del":
            event.getMessage().delete().queue();
            messageAllLogDelete(event);
            break;
        case "msg_all_log_del_confirm":
            event.getMessage().delete().queue();
            messageAllLogDeleteConfirm(event);
            break;
        case "msg_cancel":
            event.getMessage().delete().queue();
            messageLogCancel(event);
            break;
        default:
            break;
        }
    }

    @Override
    public void onSelectMenuInteraction(@NotNull SelectMenuInteractionEvent event) {
        if (!event.getMember().hasPermission(Permission.ADMINISTRATOR)) {
            event.getChannel().sendMessage(Alert.REQUIRE_ADMINISTRATOR).queue();
            return;
        }

        if (event.getComponentId().equals("menu:msg_del_category")) {
            event.getMessage().delete().queue();
            if (event.getGuild().getCategories().contains(event.getGuild().getCategoryById(event.getValues().get(0)))) {
                SelectMenu.Builder msg_del = SelectMenu.create("menu:msg_del_channel").setPlaceholder("다음, 채널을 선택해주세요!")
                        .setRequiredRange(1, 1);
                for (TextChannel channel : event.getGuild().getCategoryById(event.getGuild().getCategoryById(event.getValues().get(0)).getId()).getTextChannels()) {
                    msg_del.addOption(channel.getName(), channel.getId());
                }
                MessageEmbed embed = new EmbedBuilder().setTitle("메시지 삭제 로그 설정")
                        .setDescription("아래의 목록에서 새로운 삭제 로그 채널을 선택해주세요!").setColor(Color.GREEN)
                        .setTimestamp(Instant.now()).setFooter("Powered By MCBOT").build();
                event.getChannel().sendMessageEmbeds(embed).setActionRow(msg_del.build()).queue();
            }
            return;
        } else if (event.getComponentId().equals("menu:msg_update_category")) {
            event.getMessage().delete().queue();
            if (event.getGuild().getCategories().contains(event.getGuild().getCategoryById(event.getValues().get(0)))) {

                SelectMenu.Builder msg_update = SelectMenu.create("menu:msg_update_channel")
                        .setPlaceholder("다음, 채널을 선택해주세요!").setRequiredRange(1, 1);
                for (TextChannel channel : event.getGuild()
                        .getCategoryById(event.getGuild().getCategoryById(event.getValues().get(0)).getId())
                        .getTextChannels()) {
                    msg_update.addOption(channel.getName(), channel.getId());
                }
                MessageEmbed embed = new EmbedBuilder().setTitle("메시지 수정 로그 설정")
                        .setDescription("아래의 목록에서 새로운 수정 로그 채널을 선택해주세요!").setColor(Color.GREEN)
                        .setTimestamp(Instant.now()).setFooter("Powered By MCBOT").build();
                event.getChannel().sendMessageEmbeds(embed).setActionRow(msg_update.build()).queue();
            }
        } else if (event.getComponentId().equals("menu:msg_all_category")) {
            event.getMessage().delete().queue();
            if (event.getGuild().getCategories().contains(event.getGuild().getCategoryById(event.getValues().get(0)))) {

                SelectMenu.Builder msg_all = SelectMenu.create("menu:msg_all_channel").setPlaceholder("다음, 채널을 선택해주세요!")
                        .setRequiredRange(1, 1);
                for (TextChannel channel : event.getGuild()
                        .getCategoryById(event.getGuild().getCategoryById(event.getValues().get(0)).getId())
                        .getTextChannels()) {
                    msg_all.addOption(channel.getName(), channel.getId());
                }
                MessageEmbed embed = new EmbedBuilder().setTitle("메시지 통합 로그 설정")
                        .setDescription("아래의 목록에서 새로운 수정 로그 채널을 선택해주세요!").setColor(Color.GREEN)
                        .setTimestamp(Instant.now()).setFooter("Powered By MCBOT").build();
                event.getChannel().sendMessageEmbeds(embed).setActionRow(msg_all.build()).queue();
            }
        }

        if (event.getComponentId().equals("menu:msg_del_channel")) {
            event.getMessage().delete().queue();
            GuildData data = GuildManager.getData().getGuildData(event.getGuild());
            TextChannel channel = event.getGuild().getTextChannelById(event.getValues().get(0));
            data.setMessageDeleteLogChannel(channel);

            MessageEmbed embed = new EmbedBuilder().setTitle("메시지 삭제 로그 설정 완료!")
                    .setDescription("메시지 삭제 로그 설정이 완료되었어요!\n" + "해당 채널에 삭제 예시 로그를 보냈으니, 채널이 정확한지 확인해주세요!")
                    .addField("[ 채널 ]", channel.getAsMention(), true).setColor(Color.GREEN).setTimestamp(Instant.now())
                    .setFooter("Powered By MCBOT").build();
            event.getChannel().sendMessageEmbeds(embed).queue();
            LOGGER.info("메시지 삭제 로그가 설정됨 (" + channel.getId() + ")");

            User user = event.getMember().getUser();
            MessageEmbed test = new EmbedBuilder().addField("삭제됨", "\"삭제된 메시지\"\n첨부된 사진이나 파일은 이 메시지 아래에 나타나요!", false)
                    .addField("[ 채널 ]", event.getChannel().getAsMention(), true)
                    .addField("[ 태그 ]", event.getMember().getAsMention(), true).setColor(Color.RED)
                    .setAuthor(user.getName(), user.getAvatarUrl(), user.getAvatarUrl()).setTimestamp(Instant.now())
                    .build();
            channel.sendMessageEmbeds(test).queue();
        } else if (event.getComponentId().equals("menu:msg_update_channel")) {
            event.getMessage().delete().queue();
            GuildData data = GuildManager.getData().getGuildData(event.getGuild());
            TextChannel channel = event.getGuild().getTextChannelById(event.getValues().get(0));
            data.setMessageUpdateLogChannel(channel);

            MessageEmbed embed = new EmbedBuilder().setTitle("메시지 수정 로그 설정 완료!")
                    .setDescription("메시지 수정 로그 설정이 완료되었어요!\n" + "해당 채널에 수정 예시 로그를 보냈으니, 채널이 정확한지 확인해주세요!")
                    .addField("[ 채널 ]", channel.getAsMention(), true).setColor(Color.GREEN).setTimestamp(Instant.now())
                    .setFooter("Powered By MCBOT").build();
            event.getChannel().sendMessageEmbeds(embed).queue();
            LOGGER.info("메시지 수정 로그가 설정됨 (" + channel.getId() + ")");

            MessageEmbed test = new EmbedBuilder().setTitle("메시지 수정").addField("[ 수정 전 ]", "```수정 안된 메시지```", true)
                    .addField("[ 수정 후 ]", "```수정된 메시지```", true)
                    .addField("[ 태그 ]", event.getMember().getAsMention(), false)
                    .addField("[ 채널 ]", event.getChannel().getAsMention(), true)
                    .addField("[ 이동 ]", "수정된 메시지로 이동하는 링크가 나타나는 곳", false).setColor(Color.ORANGE)
                    .setTimestamp(Instant.now()).build();
            channel.sendMessageEmbeds(test).queue();
        } else if (event.getComponentId().equals("menu:msg_all_channel")) {
            event.getMessage().delete().queue();
            GuildData data = GuildManager.getData().getGuildData(event.getGuild());
            TextChannel channel = event.getGuild().getTextChannelById(event.getValues().get(0));
            data.setMessageUpdateLogChannel(channel);
            data.setMessageDeleteLogChannel(channel);

            MessageEmbed embed = new EmbedBuilder().setTitle("메시지 통합 로그 설정 완료!")
                    .setDescription("메시지 통합 로그 설정이 완료되었어요!\n" + "해당 채널에 각각 예시 로그를 보냈으니, 채널이 정확한지 확인해주세요!")
                    .addField("[ 채널 ]", channel.getAsMention(), true).setColor(Color.GREEN).setTimestamp(Instant.now())
                    .setFooter("Powered By MCBOT").build();
            event.getChannel().sendMessageEmbeds(embed).queue();
            LOGGER.info("메시지 통합 로그가 설정됨 (" + channel.getId() + ")");

            MessageEmbed test_update = new EmbedBuilder().setTitle("메시지 수정")
                    .addField("[ 수정 전 ]", "```수정 안된 메시지```", true).addField("[ 수정 후 ]", "```수정된 메시지```", true)
                    .addField("[ 태그 ]", event.getMember().getAsMention(), false)
                    .addField("[ 채널 ]", event.getChannel().getAsMention(), true)
                    .addField("[ 이동 ]", "수정된 메시지로 이동하는 링크가 나타나는 곳", false).setColor(Color.ORANGE)
                    .setTimestamp(Instant.now()).build();
            channel.sendMessageEmbeds(test_update).queue();

            User user = event.getMember().getUser();
            MessageEmbed test_delete = new EmbedBuilder()
                    .addField("삭제됨", "\"삭제된 메시지\"\n첨부된 사진이나 파일은 이 메시지 아래에 나타나요!", false)
                    .addField("[ 채널 ]", event.getChannel().getAsMention(), true)
                    .addField("[ 태그 ]", event.getMember().getAsMention(), true).setColor(Color.RED)
                    .setAuthor(user.getName(), user.getAvatarUrl(), user.getAvatarUrl()).setTimestamp(Instant.now())
                    .build();
            channel.sendMessageEmbeds(test_delete).queue();
        }
    }

    public void messageAllLogMain(ButtonInteractionEvent event) {
        if (!event.getMember().hasPermission(Permission.ADMINISTRATOR)) {
            event.getChannel().sendMessage(Alert.REQUIRE_ADMINISTRATOR).queue();
            return;
        }

        EmbedBuilder embed = new EmbedBuilder();
        embed.setTitle("메시지 로그 통합 설정")
        .setDescription("메시지 삭제와 수정에 대한 로그를 하나의 채널로 통합 설정하는 작업이에요!")
        .setColor(Color.GREEN)
        .setTimestamp(Instant.now()).setFooter("Powered By MCBOT");

        event.getChannel().sendMessageEmbeds(embed.build()).setActionRow(
            Button.success("set_all", "통합 로그 채널을 지정할게요!").withEmoji(Emoji.fromUnicode("📍")),
            Button.success("msg_cancel", "조금만 더 생각해볼게요..").withEmoji(Emoji.fromUnicode("🤔")))
        .queue();
    }

    public void messageAllLogSetting(ButtonInteractionEvent event) {
        if (!event.getMember().hasPermission(Permission.ADMINISTRATOR)) {
            event.getChannel().sendMessage(Alert.REQUIRE_ADMINISTRATOR).queue();
            return;
        }

        SelectMenu.Builder msg_all = SelectMenu.create("menu:msg_all_category").setPlaceholder("먼저, 카테고리를 선택해주세요!")
                .setRequiredRange(1, 1);
        for (Category category : event.getGuild().getCategories()) {
            msg_all.addOption(category.getName(), category.getId());
        }

        MessageEmbed embed = new EmbedBuilder()
        .setTitle("메시지 로그 통합 설정")
        .setDescription("아래의 목록에서 통합 로그를 설정할 카테고리를 먼저 선택해주세요!")
        .setColor(Color.GREEN)
        .setTimestamp(Instant.now())
                .setTimestamp(Instant.now()).setFooter("Powered By MCBOT")
                .build();
        event.getChannel().sendMessageEmbeds(embed).setActionRow(msg_all.build()).queue();
    }

    public void messageAllLogDelete(ButtonInteractionEvent event) {
        if (!event.getMember().hasPermission(Permission.ADMINISTRATOR)) {
            event.getChannel().sendMessage(Alert.REQUIRE_ADMINISTRATOR).queue();
            return;
        }

        GuildData data = GuildManager.getData().getGuildData(event.getGuild());

        MessageEmbed embed = new EmbedBuilder()
        .setTitle("메시지 로그 통합 채널 삭제")
        .setDescription("현재 설정된 통합 로그 채널을 길드 데이터에서 삭제 시키는 작업을 진행합니다.\n신중하게 진행해주세요!")
        .setColor(Color.RED)
        .setTimestamp(Instant.now())
        .addField("[ 채널 ]", data.getMessageDeleteLogChannel().getAsMention(), false)
        .setFooter("Powered By MCBOT")
        .build();
        event.getChannel().sendMessageEmbeds(embed).setActionRow(
            Button.danger("msg_all_log_delete_confirm", "메시지 로그 채널을 비활성화 할게요!").withEmoji(Emoji.fromUnicode("🚮")),
            Button.secondary("msg_cancel", "조금만 더 생각해볼게요...").withEmoji(Emoji.fromUnicode("🤔"))
        ).queue();
    }


    public void messageAllLogDeleteConfirm(ButtonInteractionEvent event) {
        if (!event.getMember().hasPermission(Permission.ADMINISTRATOR)) {
            event.getChannel().sendMessage(Alert.REQUIRE_ADMINISTRATOR).queue();
            return;
        }

        GuildData data = GuildManager.getData().getGuildData(event.getGuild());
        data.removeMessageDeleteLogChannel();
        data.removeMessageUpdateLogChannel();
        LOGGER.info("'" + event.getGuild().getName() + "' 서버에서 메시지 로그 통합 채널을 비활성화 시킴");
        MessageEmbed embed = new EmbedBuilder()
        .setTitle("메시지 로그 통합 채널 삭제 완료!")
        .setDescription("메시지 로그에 대한 통합 채널을 비활성화 시켰어요!\n필요하면 언제든지 다시 설정하러 와주세요!")
        .setColor(Color.GREEN)
        .setFooter("Powered By MCBOT")
        .setTimestamp(Instant.now())
        .build();
        event.getChannel().sendMessageEmbeds(embed).queue();
    }

    public void messageDeleteLogSetting(ButtonInteractionEvent event) {
        if (!event.getMember().hasPermission(Permission.ADMINISTRATOR)) {
            event.getChannel().sendMessage(Alert.REQUIRE_ADMINISTRATOR).queue();
            return;
        }

        GuildData data = GuildManager.getData().getGuildData(event.getGuild());
        EmbedBuilder embed = new EmbedBuilder().setTitle("메시지 삭제 로그 설정").setColor(Color.GREEN)
                .setTimestamp(Instant.now()).setFooter("Powered By MCBOT").setDescription(
                        "모든 메시지 삭제에 대한 로그를 띄우는 채널을 지정하는 작업이에요!\n" + "해당 서비스를 이용하는데에는 `길드 메시지 수집`에 동의 하는것으로 간주하게됩니다.\n"
                                + "해당 서비스는 봇과 웹훅등 유저가 아닌 메시지를 제외한 모든 유저의 메시지를 수집하게 됩니다.\n" + "꼭 이 점을 참고하고 이용해주세요!");
        if (!data.hasMessageDeleteLogChannel()) {
            event.getChannel().sendMessageEmbeds(embed.build())
                    .setActionRow(Button.success("msg_del_set", "로그 채널을 지정할게요!").withEmoji(Emoji.fromUnicode("📍")),
                            Button.secondary("msg_cancel", "조금만 더 생각해볼게요...").withEmoji(Emoji.fromUnicode("🤔")))
                    .queue();
        } else {
            TextChannel channel = data.getMessageDeleteLogChannel();
            embed.addField("[ 채널 ]", channel.getAsMention(), true).addField("[ 채널이 속한 카테고리 ]",
                    channel.getParentCategory().getName(), true);
            event.getChannel().sendMessageEmbeds(embed.build())
                    .setActionRow(Button.success("msg_del_change", "로그 채널을 변경할게요!").withEmoji(Emoji.fromUnicode("🔄")),
                            Button.danger("msg_del_del", "로그 채널을 비활성화 할게요...").withEmoji(Emoji.fromUnicode("🚮")),
                            Button.secondary("msg_cancel", "조금만 더 생각해볼게요...").withEmoji(Emoji.fromUnicode("🤔")))
                    .queue();
        }
    }

    public void messageDeleteLogSet(ButtonInteractionEvent event) {
        if (!event.getMember().hasPermission(Permission.ADMINISTRATOR)) {
            event.getChannel().sendMessage(Alert.REQUIRE_ADMINISTRATOR).queue();
            return;
        }

        SelectMenu.Builder msg_del = SelectMenu.create("menu:msg_del_category").setPlaceholder("먼저, 카테고리를 선택해주세요!")
                .setRequiredRange(1, 1);
        for (Category category : event.getGuild().getCategories()) {
            msg_del.addOption(category.getName(), category.getId());
        }
        MessageEmbed embed = new EmbedBuilder().setTitle("메시지 삭제 로그 설정")
                .setDescription("아래의 목록에서 새로운 삭제 로그 채널을 선택해주세요!").setColor(Color.GREEN).setTimestamp(Instant.now())
                .setFooter("Powered By MCBOT").build();
        event.getChannel().sendMessageEmbeds(embed).setActionRow(msg_del.build()).queue();
    }

    public void messageDeleteLogDelete(ButtonInteractionEvent event) {
        if (!event.getMember().hasPermission(Permission.ADMINISTRATOR)) {
            event.getChannel().sendMessage(Alert.REQUIRE_ADMINISTRATOR).queue();
            return;
        }

        MessageEmbed embed = new EmbedBuilder().setTitle("메시지 삭제 로그 비활성화")
                .setDescription("정말로 메시지 삭제 로그를 비활성화 하시겠어요?\n" + "비활성화 이후 모든 메시지 삭제에 대한 로그는 올라오지 않을거에요!")
                .setColor(Color.RED).setTimestamp(Instant.now()).setFooter("Powered By MCBOT").build();
        event.getChannel().sendMessageEmbeds(embed)
                .setActionRow(
                        Button.danger("msg_del_del_confirm", "메시지 로그를 비활성화 할게요!").withEmoji(Emoji.fromUnicode("🚮")),
                        Button.secondary("msg_cancel", "조금만 더 생각해볼게요...").withEmoji(Emoji.fromUnicode("🤔")))
                .queue();
    }

    public void messageDeleteLogDeleteConfirm(ButtonInteractionEvent event) {
        if (!event.getMember().hasPermission(Permission.ADMINISTRATOR)) {
            event.getChannel().sendMessage(Alert.REQUIRE_ADMINISTRATOR).queue();
            return;
        }

        GuildData data = GuildManager.getData().getGuildData(event.getGuild());
        data.removeMessageDeleteLogChannel();
        MessageEmbed embed = new EmbedBuilder().setTitle("메시지 삭제 로그 비활성화 완료!")
                .setDescription("메시지 삭제에 대한 로그 기능을 비활성화했어요!\n다시 채널을 지정하여 활성화 시켜주시기 전까지 로그를 띄우지 읺을게요!")
                .setTimestamp(Instant.now()).setFooter("Powered By MCBOT").setColor(Color.GREEN).build();
        event.getChannel().sendMessageEmbeds(embed).queue();
        LOGGER.info("메시지 삭제 로그가 비활성화됨 (" + event.getGuild().getId() + ")");
    }

    public void messageLogCancel(ButtonInteractionEvent event) {
        if (!event.getMember().hasPermission(Permission.ADMINISTRATOR)) {
            event.getChannel().sendMessage(Alert.REQUIRE_ADMINISTRATOR).queue();
            return;
        }

        event.getChannel().sendMessage("메시지 로그 작업을 중단합니다...").queue();
    }

    public void messageUpdateLog(ButtonInteractionEvent event) {
        if (!event.getMember().hasPermission(Permission.ADMINISTRATOR)) {
            event.getChannel().sendMessage(Alert.REQUIRE_ADMINISTRATOR).queue();
            return;
        }

        GuildData data = GuildManager.getData().getGuildData(event.getGuild());
        EmbedBuilder embed = new EmbedBuilder().setTitle("메시지 수정 로그 설정").setColor(Color.GREEN)
                .setTimestamp(Instant.now()).setFooter("Powered By MCBOT").setDescription(
                        "모든 메시지 수정에 대한 로그를 띄우는 채널을 지정하는 작업이에요!\n" + "해당 서비스를 이용하는데에는 `길드 메시지 수집`에 동의 하는것으로 간주하게됩니다.\n"
                                + "해당 서비스는 봇과 웹훅등 유저가 아닌 메시지를 제외한 모든 유저의 메시지를 수집하게 됩니다.\n" + "꼭 이 점을 참고하고 이용해주세요!");
        if (!data.hasMessageUpdateLogChannel()) {
            event.getChannel().sendMessageEmbeds(embed.build())
                    .setActionRow(Button.success("msg_update_set", "로그 채널을 지정할게요!").withEmoji(Emoji.fromUnicode("📍")),
                            Button.secondary("msg_cancel", "조금만 더 생각해볼게요...").withEmoji(Emoji.fromUnicode("🤔")))
                    .queue();
        } else {
            TextChannel channel = data.getMessageUpdateLogChannel();
            embed.addField("[ 채널 ]", channel.getAsMention(), true).addField("[ 채널이 속한 카테고리 ]",
                    channel.getParentCategory().getName(), true);
            event.getChannel().sendMessageEmbeds(embed.build())
                    .setActionRow(
                            Button.success("msg_update_change", "로그 채널을 변경할게요!").withEmoji(Emoji.fromUnicode("🔄")),
                            Button.danger("msg_update_del", "로그 채널을 비활성화 할게요...").withEmoji(Emoji.fromUnicode("🚮")),
                            Button.secondary("msg_cancel", "조금만 더 생각해볼게요...").withEmoji(Emoji.fromUnicode("🤔")))
                    .queue();
        }
    }

    public void messageUpdateLogSet(ButtonInteractionEvent event) {
        if (!event.getMember().hasPermission(Permission.ADMINISTRATOR)) {
            event.getChannel().sendMessage(Alert.REQUIRE_ADMINISTRATOR).queue();
            return;
        }

        SelectMenu.Builder msg_update = SelectMenu.create("menu:msg_update_category")
                .setPlaceholder("먼저, 카테고리를 선택해주세요!").setRequiredRange(1, 1);
        for (Category category : event.getGuild().getCategories()) {
            msg_update.addOption(category.getName(), category.getId());
        }
        MessageEmbed embed = new EmbedBuilder().setTitle("메시지 수정 로그 설정")
                .setDescription("아래의 목록에서 새로운 수정 로그 채널을 선택해주세요!").setColor(Color.GREEN).setTimestamp(Instant.now())
                .setFooter("Powered By MCBOT").build();
        event.getChannel().sendMessageEmbeds(embed).setActionRow(msg_update.build()).queue();
    }

    public void messageUpdateLogDelete(ButtonInteractionEvent event) {
        if (!event.getMember().hasPermission(Permission.ADMINISTRATOR)) {
            event.getChannel().sendMessage(Alert.REQUIRE_ADMINISTRATOR).queue();
            return;
        }

        MessageEmbed embed = new EmbedBuilder().setTitle("메시지 수정 로그 비활성화")
                .setDescription("정말로 메시지 수정 로그를 비활성화 하시겠어요?\n" + "비활성화 이후 모든 메시지 수정에 대한 로그는 올라오지 않을거에요!")
                .setColor(Color.RED).setTimestamp(Instant.now()).setFooter("Powered By MCBOT").build();
        event.getChannel().sendMessageEmbeds(embed)
                .setActionRow(
                        Button.danger("msg_update_del_confirm", "메시지 로그를 비활성화 할게요!").withEmoji(Emoji.fromUnicode("🚮")),
                        Button.secondary("msg_cancel", "조금만 더 생각해볼게요...").withEmoji(Emoji.fromUnicode("🤔")))
                .queue();
    }

    public void messageUpdateLogDeleteConfirm(ButtonInteractionEvent event) {
        if (!event.getMember().hasPermission(Permission.ADMINISTRATOR)) {
            event.getChannel().sendMessage(Alert.REQUIRE_ADMINISTRATOR).queue();
            return;
        }

        GuildData data = GuildManager.getData().getGuildData(event.getGuild());
        data.removeMessageUpdateLogChannel();
        MessageEmbed embed = new EmbedBuilder().setTitle("메시지 수정 로그 비활성화 완료!")
                .setDescription("메시지 수정에 대한 로그 기능을 비활성화했어요!\n다시 채널을 지정하여 활성화 시켜주시기 전까지 로그를 띄우지 읺을게요!")
                .setTimestamp(Instant.now()).setFooter("Powered By MCBOT").setColor(Color.GREEN).build();
        event.getChannel().sendMessageEmbeds(embed).queue();
        LOGGER.info("메시지 수정 로그가 비활성화됨 (" + event.getGuild().getId() + ")");
    }
}