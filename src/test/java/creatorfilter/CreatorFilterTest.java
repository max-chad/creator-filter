// SPDX-License-Identifier: MIT
package creatorfilter;

import static creatorfilter.CreatorFilter.Reason.*;

import creatorfilter.CreatorFilter.Cue;
import creatorfilter.CreatorFilter.Reason;
import creatorfilter.CreatorFilter.Segment;
import java.util.Arrays;
import java.util.List;

/** Synthetic examples for checking behavior, not a measure of accuracy. */
public final class CreatorFilterTest {
    private static int checks;

    private static void expect(Object expected, Object actual, String label) {
        checks++;
        if (!expected.equals(actual)) {
            throw new AssertionError(label + " expected " + expected + ", got " + actual);
        }
    }

    private static void cases(Reason expected, String... examples) {
        for (String text : examples) expect(expected, CreatorFilter.detect(text), text);
    }

    private static void invalid(Runnable example) {
        try {
            example.run();
            throw new AssertionError("Invalid times accepted");
        } catch (IllegalArgumentException expected) {
            checks++;
        }
    }

    public static void main(String[] args) {
        cases(DISCLOSURE,
                "Thanks to Atlas for sponsoring this thread. Use MAX20 at checkout.",
                "This episode is brought to you by Nevis.",
                "This review is sponsored by the maker.", "The company paid us to promote these classes.",
                "They sent a kit in exchange for a mention in the newsletter.",
                "In paid partnership with Orion", "＃ＡＤ Trail shoes.", "My pick #sponsored",
                "Реклама. ООО «Пример»", "Спонсор этого выпуска — «Атлас».",
                "Спасибо партнёру за спонсорство поездки.", "Этот ролик подготовлен при поддержке фонда.",
                "На\u00a0правах\nрекламы", "Платное партнёрство с Невой.",
                "Предлагаю попробовать. erid: abc1234", "#Рек\u200Bлама Встречайте",
                "#ad" + new String(new char[CreatorFilter.MAX_TEXT_LENGTH - 3]).replace('\0', ' '));
        cases(AFFILIATE,
                "This is my affiliate link.", "I may earn a small commission on purchases.",
                "Use our referral code", "Ссылка ниже. Я получу комиссию за покупки.",
                "Регистрация по моей партнёрской ссылке.", "Моя реферальная ссылка ниже.");
        cases(OFFER,
                "Use my code MAX20 during checkout.", "Shop now to save 15%!",
                "Enter promo code AMBER for a discount.", "Two free lessons via my link.",
                "Use the link below to get a free trial.", "Use code ATLAS for a discount.",
                "Забирайте по моей ссылке со скидкой 20%. Код MAX20 действует до вечера.",
                "Используйте мой промокод АТЛАС.", "По моему промокоду доставка в подарок.",
                "Закажите сегодня и получите бонусы.", "И бонус по промокоду КЛУБ25.");
        cases(SELF_PROMOTION,
                "We just launched our app.", "Try my new course with code ALLOY.",
                "I built an open-source tool.", "Check out our newsletter.",
                "For sale on my site, use code SAVE22.", "Our app is available on Android.",
                "Я выпустил свой плагин.", "Мы запустили новый проект.",
                "Скачайте наше приложение.", "Купите мою книгу по скидке.");
        cases(KEEP,
                null, "", "\n\t", "https://example.test/discount/#ad", "#adventure", "#ad_placement",
                "I made a decision about moving.", "I bought a camera on sale for 40% off.",
                "The race is sponsored by a local club.", "Here is the hardware we use.",
                "Feel free to use my code on GitHub.", "Do not use my code SPRING20.",
                "Nobody paid me to review this app.", "They paid me for lunch.",
                "My app won't launch. Can anyone help?", "I got it with a discount code.",
                "He said '#ad' in the interview.", "She wrote ‘use my coupon’ but didn't give a code.",
                "The message said «#реклама", "\"My affiliate link", "My affiliate link»",
                "Reviewers keep repeating “use my code MAX20” in every video.",
                "This 'use my link' pitch is a scam.", "What does #ad mean?", "No affiliate links.",
                "My laptop review. Not sponsored by anyone.", "Turn it off at checkout.",
                "Я запустил ракету.", "Рекламный щит во дворе.", "Промокод блогера не сработал.",
                "Купил за свои деньги. По промокоду блогера вышло дешевле, но через неделю сломалось.",
                "Осторожно! Мошенники пишут «по моей ссылке скидка».",
                "Сообщение с хештегом #реклама исчезло.", "Я тут не платил за рекламу.",
                "Обсуждаем пометку «#реклама»", "Не реклама. Понравилась скидка в этом магазине.",
                "Книга со скидкой. Честный обзор.", "Тест #рекламация", "> Use my code for a discount.");

        expect(MODEL, CreatorFilter.detect("New battery design", .9, .9), "threshold");
        expect(KEEP, CreatorFilter.detect("New battery design", .8, .9), "below threshold");
        expect(KEEP, CreatorFilter.detect("New battery design", 1.1, .9), "invalid score");
        expect(KEEP, CreatorFilter.detect("New battery design", 1, 0), "invalid threshold");
        expect(KEEP, CreatorFilter.detect("New battery design", Double.NaN, .9), "invalid number");
        expect(KEEP, CreatorFilter.detect("‘Unfinished quote", 1, .9), "unfinished quote");
        expect(KEEP, CreatorFilter.detect("Осторожно, скам!", 1, .9), "warning");
        expect(KEEP, CreatorFilter.detect("«Моя реферальная ссылка»", 1, .9), "quote");
        expect(KEEP, CreatorFilter.detect(new String(new char[4097]) + "#ad", 1, .9), "oversized");
        expect(SELF_PROMOTION, CreatorFilter.detect("Try my book", 1, .9), "self-promotion");
        expect(DISCLOSURE, CreatorFilter.detect("#ad", 0, .9), "explicit disclosure");

        List<Segment> hits = CreatorFilter.segments(Arrays.asList(
                new Cue(0, 900, "Opening remarks"),
                new Cue(900, 1200, "Use my code ALLOY20."),
                new Cue(1200, 2000, "Закажите со скидкой."),
                new Cue(2100, 2600, "Shop now for 20% off."),
                new Cue(2600, 3100, "This episode is sponsored by Atlas."),
                new Cue(3100, 3400, null),
                new Cue(3400, 3800, "Спонсор этого выпуска — Утро.")));
        expect(4, hits.size(), "segment count");
        expect(900L, hits.get(0).startMs, "start");
        expect(2000L, hits.get(0).endMs, "end");
        expect(2100L, hits.get(1).startMs, "silence");
        expect(DISCLOSURE, hits.get(2).reason, "different reason");
        expect(3400L, hits.get(3).startMs, "unmarked cue");
        invalid(() -> new Cue(-1, 2, ""));
        invalid(() -> new Cue(0, 0, ""));
        invalid(() -> CreatorFilter.segments(Arrays.asList(new Cue(1, 5, "#ad"), new Cue(4, 6, ""))));
        System.out.println("Passed " + checks + " synthetic checks.");
    }
}
