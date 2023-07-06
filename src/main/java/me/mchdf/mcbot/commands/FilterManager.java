package me.mchdf.mcbot.commands;

import me.mchdf.mcbot.Main;
import me.mchdf.mcbot.guild.GuildDataManager;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.Permission;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.MessageEmbed;
import net.dv8tion.jda.api.entities.automod.AutoModResponse;
import net.dv8tion.jda.api.entities.automod.AutoModRule;
import net.dv8tion.jda.api.entities.automod.build.AutoModRuleData;
import net.dv8tion.jda.api.entities.automod.build.TriggerConfig;
import net.dv8tion.jda.api.entities.channel.middleman.GuildChannel;
import net.dv8tion.jda.api.entities.emoji.Emoji;
import net.dv8tion.jda.api.events.interaction.ModalInteractionEvent;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.events.interaction.component.ButtonInteractionEvent;
import net.dv8tion.jda.api.events.interaction.component.StringSelectInteractionEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import net.dv8tion.jda.api.interactions.components.ActionRow;
import net.dv8tion.jda.api.interactions.components.buttons.Button;
import net.dv8tion.jda.api.interactions.components.selections.EntitySelectMenu;
import net.dv8tion.jda.api.interactions.components.selections.StringSelectMenu;
import net.dv8tion.jda.api.interactions.components.selections.EntitySelectMenu.SelectTarget;
import net.dv8tion.jda.api.interactions.components.text.TextInput;
import net.dv8tion.jda.api.interactions.components.text.TextInputStyle;
import net.dv8tion.jda.api.interactions.modals.Modal;

import java.awt.*;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;

// Modal에 SelectMenu가 가능할 때 재작성
public class FilterManager extends ListenerAdapter {

    /*
    리스트 rule-list V
    키워드 추가 rule-keyword-add V
    예외 키워드 추가 rule-except-add V
    규칙 생성 rule-create V
    규칙 삭제 rule-delete V
    규칙 활성화 rule-enable X
    규칙 비활성화 rule-disable X
     */
    @Override
    public void onSlashCommandInteraction(SlashCommandInteractionEvent event) {
        if (!event.getName().equals("filter-manager")) {
            return;
        }

        if (!event.getGuild().getMember(Main.bot.getSelfUser()).hasPermission(Permission.MANAGE_SERVER)) {
            event.reply("MCBOT에게 서버 설정을 수정할 권한이 없습니다.").setEphemeral(true).queue();
            return;
        }

        switch (event.getOption("option").getAsString()) {
            case "rule-list" -> {
                EmbedBuilder builder = new EmbedBuilder();
                builder
                        .setTitle("필터링 규칙 리스트")
                        .setColor(Color.CYAN)
                        .setTimestamp(Instant.now())
                        .setFooter("List from Discord AutoMod");
                for (AutoModRule autoModRules : getAutoModRules(event.getGuild())) {
                    builder
                            .addField(autoModRules.getName(), "```" + autoModRules.getFilteredKeywords() + "```", false);
                    if (!autoModRules.getAllowlist().isEmpty()) {
                        builder
                                .addField(autoModRules.getName() + " 허용 목록", "```" + autoModRules.getAllowlist() + "```", false);
                    }
                }
                event.replyEmbeds(builder.build()).setEphemeral(true).queue();
            }
            case "rule-keyword-add" -> {
                MessageEmbed embed = new EmbedBuilder()
                        .setTitle("! 주의사항 !")
                        .setColor(Color.RED)
                        .setDescription("""
                                메뉴에서 키워드를 추가 할 규칙을 선택합니다.

                                이후 나타나는 팝업에서 키워드를 추가 할 수 있습니다.
                                키워드는 최대 60자, 최대 1000개까지 추가 할 수 있습니다.
                                복수 추가의 경우 콤마(',')를 이용하여 구분짓습니다.
                                """)
                        .build();
                StringSelectMenu.Builder builder = StringSelectMenu.create("menu:filter_rule_select");
                builder
                        .setPlaceholder("키워드를 추가 할 규칙을 선택해주세요.")
                        .setMaxValues(1)
                        .setRequiredRange(1, 1);
                for (AutoModRule autoModRule : getAutoModRules(event.getGuild())) {
                    builder.addOption(autoModRule.getName(), autoModRule.getId(), Emoji.fromUnicode("📄"));
                }
                event.replyEmbeds(embed).setComponents(ActionRow.of(builder.build())).setEphemeral(true).queue();
            }
            case "rule-except-add" -> {
                MessageEmbed embed = new EmbedBuilder()
                        .setTitle("! 주의사항 !")
                        .setColor(Color.RED)
                        .setDescription("""
                                메뉴에서 예외처리 할 키워드를 추가 할 규칙을 선택합니다.

                                이후 나타나는 팝업에서 키워드를 추가 할 수 있습니다.
                                키워드는 키워드당 최대 60자, 최대 100개 까지만 추가 할 수 있습니다.
                                (기본 규칙에는 1000개 까지 추가 할 수 있습니다.)
                                복수 추가의 경우 콤마(',')를 이용하여 구분 짓습니다.
                                """)
                        .build();
                StringSelectMenu.Builder builder = StringSelectMenu.create("menu:except_rule_select");
                builder
                        .setPlaceholder("예외 키워드를 추가 할 규칙을 선택해주세요.")
                        .setMaxValues(1)
                        .setRequiredRange(1, 1);
                for (AutoModRule autoModRule : getAutoModRules(event.getGuild())) {
                    builder.addOption(autoModRule.getName(), autoModRule.getId(), Emoji.fromUnicode("📄"));
                }
                event.replyEmbeds(embed).setComponents(ActionRow.of(builder.build())).setEphemeral(true).queue();
            }
            case "rule-create" -> {
                Modal modal = Modal.create("modal:rule_create", "필터링 규칙 만들기")
                        .addComponents(ActionRow.of(
                                TextInput.create("txt:rule_create_name", "규칙 이름", TextInputStyle.SHORT)
                                        .setPlaceholder("ex) 비속어 차단 규칙")
                                        .setRequired(true)
                                        .build()
                        ))
                        .addComponents(ActionRow.of(
                                TextInput.create("txt:rule_default_keyword", "키워드 추가", TextInputStyle.PARAGRAPH)
                                        .setPlaceholder("ex) 키워드\nex) 키워드1,키워드2,키워드3 - 콤마 ( , )로 구분합니다.")
                                        .setRequired(true)
                                        .build()
                        ))
                        .build();
                event.replyModal(modal).queue();
            }
            case "rule-delete" -> {
                StringSelectMenu.Builder builder = StringSelectMenu.create("menu:rule_delete_select");
                builder
                        .setPlaceholder("삭제할 규칙을 선택해주세요. (최대 5개)")
                        .setRequiredRange(1, 5);
                for (AutoModRule autoModRule : getAutoModRules(event.getGuild())) {
                    builder.addOption(autoModRule.getName(), autoModRule.getId(), Emoji.fromUnicode("📄"));
                }
                event.replyEmbeds(
                        new EmbedBuilder()
                                .setDescription("""
                                        해당 옵션은 규칙을 비활성화 하는것이 아닌, 완전한 삭제를 진행합니다.
                                        삭제하시는 규칙을 `/filter-manager 리스트` 명령어 혹은
                                        `서버 설정 -> 보안 설정 -> AutoMod` 에서 미리 확인하신 이후에 진행하시길 권장 드립니다.
                                        """)
                                .setColor(Color.RED)
                                .build()
                ).setComponents(
                        ActionRow.of(builder.build())
                ).setEphemeral(true).queue();
            }
            case "rule-except-channel" -> {
                StringSelectMenu.Builder builder = StringSelectMenu.create("menu:rule_for_except_channel");
                builder
                    .setPlaceholder("채널 예외를 설정할 규칙을 선택해주세요.")
                    .setMaxValues(1);
                for (AutoModRule autoModRule : getAutoModRules(event.getGuild())) {
                    builder.addOption(autoModRule.getName(), autoModRule.getId(), Emoji.fromUnicode("📄"));
                }
                EmbedBuilder embed = new EmbedBuilder();
                embed
                .setDescription("""
                        필터링 규칙을 적용하지 않을 채널을 설정합니다.
                        선택한 항목의 채널은 `서버 설정 -> 보안 설정 -> AutoMod` 에서도 확인이 가능합니다.
                        """)
                .setColor(Color.CYAN);
                event.replyEmbeds(embed.build())
                .setComponents(
                    ActionRow.of(builder.build())
                ).setEphemeral(true)
                .queue();
            }
        }
    }

    public List<AutoModRule> getAutoModRules(Guild guild) {
        return guild.retrieveAutoModRules().complete();
    }

    public static HashMap<String, String> ruleSelects = new HashMap<>();
    public static HashMap<String, List<String>> ruleDelSelects = new HashMap<>();
    public static HashMap<String, String> ruleExSelect = new HashMap<>();
    public static final String TXT_KEYWORD_INPUT_PLACEHOLDER = "ex) 키워드\nex) 키워드1,키워드2,키워드3 - 콤마 ( , )로 구분합니다.";

    @Override
    public void onStringSelectInteraction(StringSelectInteractionEvent event) {
        if (event.getComponentId().equals("menu:filter_rule_select")) {
            ruleSelects.put(event.getUser().getId(), event.getValues().get(0));
            Modal.Builder inputKeyword = Modal.create("modal:filter_keyword_modal", "필터링 규칙 추가하기");
            TextInput input = TextInput.create("txt:filter_keyword_input", "추가 할 키워드를 입력해주세요.", TextInputStyle.PARAGRAPH)
                    .setRequired(true)
                    .setPlaceholder(TXT_KEYWORD_INPUT_PLACEHOLDER)
                    .build();
            inputKeyword.addComponents(ActionRow.of(input));
            event.replyModal(inputKeyword.build()).queue();
        } else if (event.getComponentId().equals("menu:except_rule_select")) {
            ruleSelects.put(event.getUser().getId(), event.getValues().get(0));
            Modal.Builder inputKeyword = Modal.create("modal:except_keyword_modal", "필터링 예외 규칙 추가하기");
            TextInput input = TextInput.create("txt:except_keyword_input", "추가 할 키워드를 입력해주세요.", TextInputStyle.PARAGRAPH)
                    .setRequired(true)
                    .setPlaceholder(TXT_KEYWORD_INPUT_PLACEHOLDER)
                    .build();
            inputKeyword.addComponents(ActionRow.of(input));
            event.replyModal(inputKeyword.build()).queue();
        } else if (event.getComponentId().equals("menu:rule_delete_select")) {
            List<String> rules = new ArrayList<>();
            List<String> ruleNameList = new ArrayList<>();
            for (String value : event.getValues()) {
                rules.add(value);
                ruleNameList.add(event.getGuild().retrieveAutoModRuleById(value).complete().getName());
            }
            ruleDelSelects.put(event.getUser().getId(), rules);
            StringSelectMenu.Builder builder = StringSelectMenu.create("menu:rule_delete_select");
            builder
                    .setPlaceholder("삭제할 규칙을 선택해주세요. (최대 5개)")
                    .setRequiredRange(1, 5);
            for (AutoModRule autoModRule : getAutoModRules(event.getGuild())) {
                builder.addOption(autoModRule.getName(), autoModRule.getId(), Emoji.fromUnicode("📄"));
            }

            MessageEmbed embed = new EmbedBuilder()
                    .setTitle("삭제할 규칙 선택중")
                    .setDescription("""
                            해당 옵션은 규칙을 비활성화 하는것이 아닌, 완전한 삭제를 진행합니다.
                            삭제하시는 규칙을 `/filter-manager 리스트` 명령어 혹은
                            `서버 설정 -> 보안 설정 -> AutoMod` 에서 미리 확인하신 이후에 진행하시길 권장 드립니다.
                            """)
                    .addField("[ 선택된 규칙 ]", ruleNameList.toString(), false)
                    .setColor(Color.YELLOW)
                    .setTimestamp(Instant.now())
                    .build();
            event.editMessageEmbeds(embed).setComponents(
                    ActionRow.of(builder.build()),
                    ActionRow.of(Button.danger("btn:rule_delete_confirm", "삭제").withEmoji(Emoji.fromUnicode("🗑️"))),
                    ActionRow.of(Button.secondary("btn:rule_cancel", "취소"))
            ).queue();
        } else if (event.getComponentId().equals("menu:rule_for_except_channel")) {
            StringSelectMenu.Builder builder = StringSelectMenu.create("menu:rule_for_except_channel");
                builder
                    .setPlaceholder("채널 예외를 설정할 규칙을 선택해주세요.")
                    .setMaxValues(1);
                for (AutoModRule autoModRule : getAutoModRules(event.getGuild())) {
                    builder.addOption(autoModRule.getName(), autoModRule.getId(), Emoji.fromUnicode("📄"));
                }
            EmbedBuilder embed = new EmbedBuilder();
                embed
                .setDescription("""
                        필터링 규칙을 적용하지 않을 채널을 설정합니다.
                        선택한 항목의 채널은 `서버 설정 -> 보안 설정 -> AutoMod` 에서도 확인이 가능합니다.
                        """)
                .setColor(Color.CYAN);
            AutoModRule rule = event.getGuild().retrieveAutoModRuleById(event.getValues().get(0)).complete();
            if (rule.getExemptChannels().isEmpty()) {
                embed
                .addField("[ 선택된 채널 ]","```없음```", true);
            } else {
                List<String> channels = new ArrayList<>();
                for (GuildChannel exemptChannels : rule.getExemptChannels()) {
                    channels.add(exemptChannels.getName());
                }
                embed
                    .addField("[ 선택된 채널 ]", "```" + channels + "```", true);
            }

            
            event.editMessageEmbeds(embed.build()).setComponents(
                ActionRow.of(builder.build()),
                ActionRow.of(Button.primary("btn:except_rule_confirm", "확정"))   
            ).queue();
            ruleExSelect.put(event.getUser().getId(), rule.getId());
        }
    }

    @Override
    public void onButtonInteraction(ButtonInteractionEvent event) {
        switch (event.getButton().getId()) {
            case "btn:rule_delete_confirm" -> {
                List<String> ruleNameList = new ArrayList<>();
                for (String id : ruleDelSelects.get(event.getUser().getId())) {
                    AutoModRule rule = event.getGuild().retrieveAutoModRuleById(id).complete();
                    ruleNameList.add(rule.getName());
                    rule.delete().queue();
                }
                MessageEmbed embed = new EmbedBuilder()
                        .setTitle("규칙 삭제 완료")
                        .addField("[ 삭제된 규칙 ]", ruleNameList.toString(), false)
                        .setColor(Color.CYAN)
                        .setTimestamp(Instant.now())
                        .build();
                event.editMessageEmbeds(embed).setComponents().queue();
                ruleDelSelects.remove(event.getUser().getId());
            }
            case "btn:rule_cancel" -> {
                MessageEmbed embed = new EmbedBuilder()
                        .setDescription("작업을 취소하였습니다.")
                        .setColor(Color.RED)
                        .build();
                event.editMessageEmbeds(embed).setComponents().queue();
                ruleDelSelects.remove(event.getUser().getId());
            }
            case "btn:except_rule_confirm" -> {
                EntitySelectMenu menu = EntitySelectMenu.create("menu:except_channel_select", SelectTarget.CHANNEL)
                .setPlaceholder("채널을 선택해주세요! (최대 25개)")
                .setMaxValues(25)
                .build();
                AutoModRule rule = event.getGuild().retrieveAutoModRuleById(ruleExSelect.get(event.getUser().getId())).complete();
                MessageEmbed embed = new EmbedBuilder()
                    .setDescription("필터링을 적용하지 않을 채널을 선택해주세요.")
                    .addField("[ 선택된 규칙 ]", rule.getName(), false)
                    .setColor(Color.CYAN)
                    .build();
                event.editMessageEmbeds(embed).setComponents(
                    ActionRow.of(menu)
                ).queue();
            }
        }
    }

    @Override
    public void onModalInteraction(ModalInteractionEvent event) {

        switch (event.getModalId()) {
            case "modal:rule_create" -> {
                String title = event.getValue("txt:rule_create_name").getAsString();
                String[] default_keywords = event.getValue("txt:rule_default_keyword").getAsString().split(",");
                TriggerConfig config = TriggerConfig.keywordFilter(default_keywords);
                AutoModRuleData data = AutoModRuleData.onMessage(title, config)
                        .putResponses(AutoModResponse.blockMessage())
                        .setEnabled(true)
                        .putResponses(AutoModResponse.sendAlert(GuildDataManager.getData().fromGuild(event.getGuild()).getEntryLogChannel()));
                AutoModRule rule = event.getGuild().createAutoModRule(data).complete();
                MessageEmbed embed = new EmbedBuilder()
                        .setTitle("새로운 메시지 필터링 규칙 생성 완료")
                        .setColor(Color.GREEN)
                        .setTimestamp(Instant.now())
                        .addField(rule.getName(), "```" + rule.getFilteredKeywords() + "```", true)
                        .build();
                event.replyEmbeds(embed).queue();
            }
            case "modal:filter_keyword_modal" -> {
                String keyword = event.getValue("txt:filter_keyword_input").getAsString();
                System.out.println(keyword);
                String ruleId = ruleSelects.get(event.getUser().getId());
                ruleSelects.remove(event.getUser().getId());
                AutoModRule rule = event.getGuild().retrieveAutoModRuleById(ruleId).complete();
                List<String> keywords = new ArrayList<>(rule.getFilteredKeywords());
                if (keyword.contains(",")) {
                    List<String> keywordList = new ArrayList<>(Arrays.asList(keyword.split(",")));
                    keywords.addAll(keywordList);
                } else {
                    keywords.add(keyword);
                }
                System.out.println(keywords);
                rule.getManager().setTriggerConfig(TriggerConfig.keywordFilter(keywords)).queue();
                MessageEmbed embed = new EmbedBuilder()
                        .setTitle("키워드 추가")
                        .setDescription("필터링 키워드 추가가 완료되었습니다.")
                        .setColor(Color.GREEN)
                        .addField("[ Rule ]", rule.getName(), false)
                        .addField("[ Keyword ]", "```" + keyword + "```", false)
                        .setTimestamp(Instant.now())
                        .build();
                event.editMessageEmbeds(embed).setComponents().queue();
            }
            case "modal:except_keyword_modal" -> {
                String keyword = event.getValue("txt:except_keyword_input").getAsString();
                System.out.println(keyword);
                String ruleId = ruleSelects.get(event.getUser().getId());
                ruleSelects.remove(event.getUser().getId());
                AutoModRule rule = event.getGuild().retrieveAutoModRuleById(ruleId).complete();
                List<String> allow_list = new ArrayList<>(rule.getAllowlist());
                List<String> keyword_list = new ArrayList<>(rule.getFilteredKeywords());
                if (keyword.contains(",")) {
                    List<String> keywordList = new ArrayList<>(Arrays.asList(keyword.split(",")));
                    allow_list.addAll(keywordList);
                } else {
                    allow_list.add(keyword);
                }
                System.out.println(allow_list);
                rule.getManager().setTriggerConfig(TriggerConfig.keywordFilter(keyword_list).setAllowList(allow_list)).queue();
                MessageEmbed embed = new EmbedBuilder()
                        .setTitle("키워드 추가")
                        .setDescription("필터링 예외 키워드 추가가 완료되었습니다.")
                        .setColor(Color.GREEN)
                        .addField("[ Rule ]", rule.getName(), false)
                        .addField("[ Keyword ]", "```" + keyword + "```", false)
                        .setTimestamp(Instant.now())
                        .build();
                event.editMessageEmbeds(embed).setComponents().queue();
            }
        }
    }
}
