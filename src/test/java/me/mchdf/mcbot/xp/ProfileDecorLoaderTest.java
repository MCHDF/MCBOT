package me.mchdf.mcbot.xp;

import me.mchdf.mcbot.xp.ProfileDecorLoader.Described;
import me.mchdf.mcbot.xp.card.CardFonts;
import net.dv8tion.jda.api.utils.data.DataObject;
import org.junit.jupiter.api.Test;

import java.awt.Color;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

/** Discord 유저 정보(JSON)에서 프로필 꾸미기를 읽는 부분만 확인합니다 (네트워크 없이). */
class ProfileDecorLoaderTest {

    @Test
    void readsDecorationNameplateAndNameStyle() {
        Described described = ProfileDecorLoader.parse(DataObject.fromJson("""
                {
                  "id": "1",
                  "avatar_decoration_data": {"asset": "a_0123456789abcdef", "sku_id": "2", "expires_at": null},
                  "collectibles": {"nameplate": {"sku_id": "3", "asset": "nameplates/sample_set/3/", "label": "x", "palette": "white"}},
                  "display_name_styles": {"font_id": 10, "effect_id": 2, "colors": [8277963, 6802328]}
                }"""));
        assertEquals("a_0123456789abcdef", described.decorationAsset());
        assertEquals("nameplates/sample_set/3/", described.nameplateAsset());
        assertNotNull(described.nameStyle());
        assertEquals(CardFonts.Family.SINISTRE, described.nameStyle().family());
        assertEquals(List.of(new Color(0x7E4FCB), new Color(0x67CB98)), described.nameStyle().colors());
        assertEquals(true, described.nameStyle().isGradient());
    }

    @Test
    void missingOrNullFieldsMeanNoDecor() {
        for (String json : List.of(
                "{\"id\": \"1\"}",
                "{\"id\": \"1\", \"avatar_decoration_data\": null, \"collectibles\": null, \"display_name_styles\": null}",
                "{\"id\": \"1\", \"collectibles\": {}, \"avatar_decoration_data\": {\"asset\": null}}",
                // 기본 글꼴에 색도 없으면 스타일이 없는 것과 같다.
                "{\"id\": \"1\", \"display_name_styles\": {\"font_id\": 11, \"effect_id\": 1, \"colors\": []}}")) {
            Described described = ProfileDecorLoader.parse(DataObject.fromJson(json));
            assertNull(described.decorationAsset(), json);
            assertNull(described.nameplateAsset(), json);
            assertNull(described.nameStyle(), json);
        }
    }

    @Test
    void assetsThatDoNotLookLikeCdnPathsAreIgnored() {
        Described described = ProfileDecorLoader.parse(DataObject.fromJson("""
                {
                  "avatar_decoration_data": {"asset": "../../evil?x=1"},
                  "collectibles": {"nameplate": {"asset": "nameplates/../secret/"}}
                }"""));
        assertNull(described.decorationAsset());
        assertNull(described.nameplateAsset());

        // 끝의 "/"가 빠져 있어도 경로로 쓸 수 있게 맞춘다.
        Described noSlash = ProfileDecorLoader.parse(DataObject.fromJson(
                "{\"collectibles\": {\"nameplate\": {\"asset\": \"nameplates/sample_set/3\"}}}"));
        assertEquals("nameplates/sample_set/3/", noSlash.nameplateAsset());
    }

    @Test
    void nameStyleKeepsAtMostFiveColorsAndDefaultFontWithColors() {
        Described described = ProfileDecorLoader.parse(DataObject.fromJson(
                "{\"display_name_styles\": {\"font_id\": 11, \"effect_id\": 1, \"colors\": [1, 2, 3, 4, 5, 6, 7]}}"));
        assertNotNull(described.nameStyle());
        assertNull(described.nameStyle().family());
        assertEquals(5, described.nameStyle().colors().size());
    }
}
