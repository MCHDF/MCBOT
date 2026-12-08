package me.mchdf.mcbot.log;

import java.awt.Color;
import java.time.Instant;
import java.util.EnumSet;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import me.mchdf.mcbot.Main;
import me.mchdf.mcbot.database.query.Channel;
import me.mchdf.mcbot.guild.GuildData;
import me.mchdf.mcbot.guild.GuildDataManager;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.Permission;
import net.dv8tion.jda.api.components.actionrow.ActionRow;
import net.dv8tion.jda.api.components.buttons.Button;
import net.dv8tion.jda.api.components.selections.EntitySelectMenu;
import net.dv8tion.jda.api.entities.IMentionable;
import net.dv8tion.jda.api.entities.Role;
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;
import net.dv8tion.jda.api.entities.emoji.Emoji;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.events.interaction.component.ButtonInteractionEvent;
import net.dv8tion.jda.api.events.interaction.component.EntitySelectInteractionEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;

import javax.swing.*;

public class EntryChannel extends ListenerAdapter {

    public static Button cancel = Button.danger("btn:entryCh_cancel", "취소").withEmoji(Emoji.fromUnicode("❌"));

    public static void showEntrySetter(SlashCommandInteractionEvent event) {
        GuildData data = GuildDataManager.getData().fromGuild(event.getGuild());
        EmbedBuilder builder = new EmbedBuilder();

        builder
                .setTitle("서버 입퇴장 로그 설정")
                .setColor(Color.CYAN)
                .setFooter(event.getGuild().getName())
                .setTimestamp(Instant.now())
                .setThumbnail(event.getGuild().getIconUrl())
                .setDescription("서버에 입장/퇴장하는 유저들을 표시하는 로그 기능입니다.");

        if (data.hasEntryLogChannel()) {
            builder
                    .addField("[ 현재 설정된 채널 ]", data.getEntryLogChannel().getAsMention(), true);
            Button re_set = Button.primary("btn:entryCh_reset", "채널 재설정").withEmoji(Emoji.fromUnicode("🔄"));
            Button remove = Button.danger("btn:entryCh_remove", "채널 비활성화").withEmoji(Emoji.fromUnicode("🗑️"));
            Button reRole = Button.primary("btn:entryCh_re_role", "역할 재설정").withEmoji(Emoji.fromUnicode("🔄"));
            event.replyEmbeds(builder.build()).addComponents(ActionRow.of(re_set, reRole, remove, cancel)).setEphemeral(true).queue();
        } else {
            builder
                    .addField("[ 현재 설정된 채널 ]", "채널이 설정되어있지 않습니다.", true);
            Button create = Button.primary("btn:entryCh_set", "채널 설정").withEmoji(Emoji.fromUnicode("🛠️"));
            event.replyEmbeds(builder.build()).addComponents(ActionRow.of(create, cancel)).setEphemeral(true).queue();
        }
    }

    /**
     * EntryLog 버튼 허브같은 느낌...?
     */
    @Override
    public void onButtonInteraction(ButtonInteractionEvent event) {
        switch (event.getComponentId()) {
            case "btn:entryCh_reset", "btn:entryCh_set" -> setEntryLogChannel(event);
            case "btn:entryCh_re_role", "btn:entryCh_role_set" -> setEntryLogRole(event);
            case "btn:entryCh_role_set_confirm" -> confirmEntryLogRole(event, GuildDataManager.getData().fromGuild(event.getGuild()).getTmpIMentionablesRoleList());
            case "btn:entryCh_remove" -> removeEntryLogChannel(event, GuildDataManager.getData().fromGuild(event.getGuild()));
            case "btn:entryCh_rm_confirm" -> confirmRemoveEntryLogChannel(event);
            case "btn:entryCh_cancel" -> {
                GuildDataManager.getData().fromGuild(event.getGuild()).cleanTmpIMentionablesRoleList();
                GuildDataManager.getData().fromGuild(event.getGuild()).cleanTmpRoleSet();
                event.editMessageEmbeds(
                        new EmbedBuilder()
                                .setTitle("취소")
                                .setDescription("명령을 취소하였습니다.")
                                .setColor(Color.decode("#FF4464"))
                                .build()
                ).setComponents().queue();
            }
        }
    }

    /**
     * Entrylog 셀렉트 메뉴 허브
     */

    @Override
    public void onEntitySelectInteraction(EntitySelectInteractionEvent event) {
        switch (event.getComponentId()) {
            case "menu:entryCh_setter" ->
                    activeEntryLogChannel(event, GuildDataManager.getData().fromGuild(event.getGuild()));
            case "menu:entryCh_role_setter" -> {
                StringBuilder sBuilder = new StringBuilder();
                event.getValues().forEach(iMentionable -> {
                    sBuilder.append(iMentionable.getAsMention());
                });
                ObjectList<IMentionable> iMentionables = new ObjectArrayList<>();
                iMentionables.addAll(event.getValues());

                GuildDataManager.getData().fromGuild(event.getGuild()).setTmpIMentionablesRoleList(iMentionables);
                EmbedBuilder builder = new EmbedBuilder();
                builder
                        .setTitle("서버 입퇴장 로그 설정")
                        .setColor(Color.YELLOW)
                        .setTimestamp(Instant.now())
                        .setFooter(event.getGuild().getName())
                        .setThumbnail(event.getGuild().getIconUrl())
                        .setDescription("로그채널을 열람할 수 있는 역할을 지정해주세요! (최대 25개)")
                        .addField("[ 현재 선택된 역할 ]", sBuilder.toString(), true);
                event.editMessageEmbeds(builder.build()).queue();
            }
            default -> {
            }
        }
    }

    public static void setEntryLogChannel(ButtonInteractionEvent event) {
        EntitySelectMenu.Builder menu = EntitySelectMenu.create("menu:entryCh_setter", EntitySelectMenu.SelectTarget.CHANNEL);
        EmbedBuilder builder = new EmbedBuilder();

        builder
                .setTitle("서버 입퇴장 로그 설정")
                .setColor(Color.YELLOW)
                .setTimestamp(Instant.now())
                .setFooter(event.getGuild().getName())
                .setThumbnail(event.getGuild().getIconUrl())
                .setDescription("유저들의 입퇴장 로그를 표시할 채널을 선택해주세요!");

        event.editMessageEmbeds(builder.build()).setComponents(ActionRow.of(menu.build())).queue();
    }

    public static void activeEntryLogChannel(EntitySelectInteractionEvent event, GuildData data) {
        try {
            TextChannel channel = event.getGuild().getTextChannelById(event.getValues().get(0).getAsMention().replaceAll("[^\\d]", ""));
            data.setEntryLogChannel(channel);
            EmbedBuilder builder = new EmbedBuilder();
            builder
                    .setTitle("서버 입퇴장 로그 설정 완료")
                    .setColor(Color.GREEN)
                    .setTimestamp(Instant.now())
                    .setFooter(event.getGuild().getName())
                    .setThumbnail(event.getGuild().getIconUrl())
                    .setDescription("서버 입퇴장 로그를 표시할 채널이 설정되었습니다.")
                    .addField("[ 채널 ]", channel.getAsMention(), true);
            event.editMessageEmbeds(builder.build()).setComponents().queue();
            channel.sendMessageEmbeds(

                    new EmbedBuilder()
                            .setTitle("환영합니다! (채널 확인용)")
                            .addField("[ 이름 ]", "로그 채널 관리자", true)
                            .addField("[ 태그 ]", Main.bot.getSelfUser().getAsMention(), true)
                            .setThumbnail(Main.bot.getSelfUser().getAvatarUrl())
                            .setFooter(event.getGuild().getName())
                            .setTimestamp(Instant.now())
                            .setColor(Color.GREEN)
                            .build(),
                    new EmbedBuilder()
                            .setTitle("안녕히가세요...(채널 확인용)")
                            .setColor(Color.RED)
                            .setFooter(event.getGuild().getName())
                            .setTimestamp(Instant.now())
                            .setThumbnail(Main.bot.getSelfUser().getAvatarUrl())
                            .addField("[ 이름 ]", "로그 채널 관리자", true)
                            .addField("[ 태그 ]", Main.bot.getSelfUser().getAsMention(), true)
                            .build()
            ).queue();

        } catch (Exception e) {
            event.editMessage("명령 처리도중에 문제가 발생하였습니다.\n```" + e.getStackTrace() + "```").queue();
        }
    }

    public static void setEntryLogRole(ButtonInteractionEvent event) {
        EntitySelectMenu.Builder menu = EntitySelectMenu.create("menu:entryCh_role_setter", EntitySelectMenu.SelectTarget.ROLE).setMaxValues(25);
        Button confirm = Button.primary("btn:entryCh_role_set_confirm", "확정하기").withEmoji(Emoji.fromUnicode("✅"));
        EmbedBuilder builder = new EmbedBuilder();
        builder
                .setTitle("서버 입퇴장 로그 설정")
                .setColor(Color.YELLOW)
                .setTimestamp(Instant.now())
                .setFooter(event.getGuild().getName())
                .setThumbnail(event.getGuild().getIconUrl())
                .setDescription("로그 채널을 열람할 수 있는 역할을 지정해주세요! (최대 25개)");

        event.editMessageEmbeds(builder.build()).setComponents(
                ActionRow.of(menu.build()), ActionRow.of(confirm, cancel)
        ).queue();
    }

    public static void confirmEntryLogRole(ButtonInteractionEvent event, ObjectList<IMentionable> list) {
        GuildData data = GuildDataManager.getData().fromGuild(event.getGuild());
        EmbedBuilder builder = new EmbedBuilder();

        builder
                .setTitle("서버 입퇴장 로그 설정")
                .setColor(Color.GREEN)
                .setTimestamp(Instant.now())
                .setFooter(event.getGuild().getName())
                .setThumbnail(event.getGuild().getIconUrl())
                .setDescription("로그 채널을 열람 할 수 있는 역할을 지정하였습니다.");

        StringBuilder sBuilder = new StringBuilder();
        ObjectList<Role> roles = new ObjectArrayList<>();
        list.forEach(imentionable -> {
            sBuilder.append(imentionable.getAsMention() + " ");
            roles.add(event.getGuild().getRoleById(imentionable.getId()));
        });
        builder
                .addField("[ 역할 ]", sBuilder.toString(), true);
        event.editMessageEmbeds(builder.build()).setComponents().queue();
        try {
            data.getEntryLogChannel().getManager().clearOverridesRemoved().clearOverridesAdded();
            Channel.updateEntryLogChannel(event.getGuild().getId(), data.getEntryLogChannelID());
            roles.forEach(role -> data.getEntryLogChannel().getManager().putRolePermissionOverride(role.getIdLong(), EnumSet.of(Permission.VIEW_CHANNEL), null).queue());
            data.cleanTmpIMentionablesRoleList();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public static void removeEntryLogChannel(ButtonInteractionEvent event, GuildData data) {
        EmbedBuilder builder = new EmbedBuilder();

        builder
                .setTitle("서버 입퇴장 로그 비활성화")
                .setColor(Color.RED)
                .setTimestamp(Instant.now())
                .setFooter(event.getGuild().getName())
                .setThumbnail(event.getGuild().getIconUrl())
                .setDescription("현재 설정된 채널을 비활성화 하시겠습니까?\n_다시 활성화를 하기 위해서는 채널을 다시 설정하여야합니다._")
                .addField("[ 현재 설정된 채널 ]", data.getEntryLogChannel().getAsMention(), true);

        event.editMessageEmbeds(builder.build()).setComponents(
                ActionRow.of(
                        Button.danger("btn:entryCh_rm_confirm", "비활성화").withEmoji(Emoji.fromUnicode("❌")), cancel
                )
        ).queue();
    }

    public static void confirmRemoveEntryLogChannel(ButtonInteractionEvent event) {
        EmbedBuilder builder = new EmbedBuilder();

        builder
                .setTitle("서버 입퇴장 로그 비활성화")
                .setColor(Color.GRAY)
                .setTimestamp(Instant.now())
                .setFooter(event.getGuild().getName())
                .setThumbnail(event.getGuild().getIconUrl())
                .setDescription("입퇴장 로그 채널의 비활성화를 완료하였습니다.");

        event.editMessageEmbeds(builder.build()).setComponents().queue();
        GuildDataManager.getData().fromGuild(event.getGuild().getId()).removeEntryLogChannel();
        Channel.removeEntryLogChannel(event.getGuild().getId());

    }
}
