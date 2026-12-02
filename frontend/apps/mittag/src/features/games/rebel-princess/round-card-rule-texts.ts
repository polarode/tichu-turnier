import type { Locale } from '@/shared/i18n/locale.ts';
import { RoundCard } from '@/vocabulary/round-card.enum.ts';

/**
 * The rule printed on each Round Card, by the language it has been written in. German is written;
 * the English rules are still to come, and a language whose card has no text shows no rule at all
 * rather than a German line on an English screen (ADR 0007).
 *
 * A blank line inside a text breaks it into paragraphs, as the printed card does. This is why the
 * rules sit here and not in the i18n catalogs: catalog parity is enforced by a test, and a
 * half-translated card set would fail it — while shipping the rules one language at a time is
 * exactly what we want. `en: {}` is the placeholder to fill in.
 */
const RULE_TEXTS: Record<Locale, Partial<Record<RoundCard, string>>> = {
    de: {
        ONCE_UPON_A_TIME: 'Ohne zusätzliche Regel.',
        INVITATION: 'Ohne zusätzliche Regel.',
        MASQUERADE_BALL:
            'In dieser Runde spielen alle außer der Person, die den Stich beginnt, ihre Karten verdeckt aus und folgen dabei den üblichen Regeln. Nachdem alle ihre Karten gespielt haben, dreht ihr sie um und prüft, wer den Stich gewonnen hat.',
        ROYAL_DECREE:
            'Die Karten in der Königinnen-Farbe gewinnen immer den Stich. Wenn es mehr als eine Königinnen-Karte gibt, gewinnt diejenige mit dem höchsten Wert.',
        MUSICAL_CHAIRS:
            'Nach jedem Stich gebt ihr alle gleichzeitig eine Karte verdeckt aus eurer Hand an die Person rechts von euch weiter.',
        PETS_REVENGE: 'Am Ende der Runde zählen auch Tiere als 1 Antrag (und der Frosch 6!).',
        LATE_TO_THE_BALL:
            'Vor dem ersten Stich, nach der Weitergabe der Karten, legt ihr alle je eine Karte aus eurer Hand verdeckt vor euch ab. Diese Karten werden im letzten Stich der Runde gemäß den normalen Regeln gespielt.',
        POISONED_APPLE:
            'In dieser Runde sind alle Karten, die nicht der Trumpffarbe angehören, höherwertiger und gewinnen den Stich. Wenn mehr als eine Person nicht bedienen konnte, gewinnt davon die Person mit der gespielten Karte mit dem höchsten Wert. Bei Gleichstand gewinnt, wer hiervon zuletzt die Karte gespielt hat.',
        CRYSTAL_CLEAR:
            'Zu Beginn der Runde wählt ihr eine der Farben aus eurer Hand und legt alle Karten dieser Farbe vor euch aus. Die Runde wird mit diesen Karten offen gespielt. Die aufgedeckten Karten gehören immer noch zu eurer Hand und können wie gewohnt gespielt werden.',
        UPSIDE_DOWN:
            'Jede gespielte 6 kehrt die Reihenfolge der Zahlen für diesen Stich um. Damit wird z. B. 12 die Karte mit dem niedrigsten Wert und 1 die höchste. Wird eine weitere 6 gespielt, wird die Reihenfolge erneut umgekehrt.',
        DANCING_QUEENS:
            'Bei der Wertung der Anträge trennt jede Person die gewonnenen Prinzen und Königinnen in den von ihr gewonnenen Stichen. Ein Paar aus Prinz und Königin mit gleicher Zahl zählt als 3 Anträge. Paare, die in der Zahl nicht übereinstimmen, zählen als 2 Anträge. Einzelne Prinzen zählen wie üblich als 1 Antrag.',
        THE_PRINCE_ALWAYS_RINGS_TWICE:
            'Nachdem ihr alle eure erste Karte gespielt habt, spielt ihr in jeden Stich dieser Runde reihum eine zweite Karte gemäß der Regeln. Um zu prüfen, wer den Stich gewinnt, addiert die Werte eurer Karten der Trumpffarbe. Bei einem Gleichstand gewinnt die Person, die die höhere Karte der Trumpffarbe gespielt hat. Wenn nur eine der beiden Karten zur Trumpffarbe gehört, wird die andere nicht berücksichtigt.',
        WEDDING_GIFT:
            'Legt vor jedem Stich alle je eine Karte von der Hand verdeckt auf einen gemeinsamen Stapel. Wer den Stich gewinnt, bekommt den Stapel als zusätzlichen Stich. Es werden daher nur die Hälfte der Stiche gespielt.',
        AFTER_PARTY:
            'Teilt eure Handkarten in zwei gleiche Hälften und legt eine davon verdeckt beiseite. Spielt zuerst eine Hälfte eurer Hand, dann die andere.',
        BATHROOM_BREAK:
            'Prinzen zählen als doppelt so viele Anträge, außer für die Person, die bisher im Spiel die meisten Anträge gesammelt hat.',
        SINGLE_FAIRY:
            'Am Ende der Runde entfernt jede gewonnene Fee 1 Antrag. In dieser Runde könnt ihr eine negative Anzahl von Anträgen erzielen.',
        BLIND_MANS_BLUFF:
            'Teilt eure Handkarten in zwei gleiche Hälften und legt eine davon verdeckt beiseite. Spielt zuerst eine Hälfte eurer Hand und gebt dann die andere Hälfte an die Person zu eurer Rechten, damit sie sie spielen kann.',
        MIDNIGHT_MAKEOVER:
            'Die Feen sind Joker und können jede Farbe bedienen. Sie können immer gespielt werden und solange ihr welche habt, müsst ihr bedienen. Wer die höchste Zahl gespielt hat (von der Trumpffarbe oder den Feen), gewinnt den Stich. Bei Gleichstand gewinnt, wer zuletzt eine Karte gespielt hat. Wenn ein Stich mit einer Fee begonnen wird, sind die Feen die Trumpffarbe.',
        PASS_THE_BOUQUET:
            'Die zuletzt in den Stich gespielte Farbe ist die aktuelle Trumpffarbe und muss von den nachfolgenden Personen bedient werden, sofern möglich. Den Stich gewinnt die höchste Karte der zuletzt gespielten Farbe. Beispiel: Person A beginnt mit Königinnen. Person B kann nicht bedienen und spielt ein Tier, das damit zur neuen Trumpffarbe wird.',
        HAGGLE_WITH_THE_HAG:
            'Gewinnst du einen Stich, darfst du eine Karte von deiner Hand aufdecken und gegen eine Karte aus dem Stich austauschen. Die ausgetauschte Karte darf nicht die sein, die du zuvor gespielt hast.',
        ODDS_AND_EVENS:
            'Zusätzlich zur Trumpffarbe müsst ihr gerade oder ungerade Karten spielen, passend zur Karte, mit der der Stich begonnen wurde. Wenn ihr diese Regel nicht befolgen könnt, müsst ihr die Trumpffarbe bedienen. Könnt ihr das nicht, hat das Spielen einer geraden oder ungeraden Karte wieder Vorrang.',
        THE_SAME_OLD_STORY:
            'Jeder Prinz zählt in dieser Runde als -1 Antrag. Es ist also ratsam, Stiche mit Prinzen zu gewinnen. Der Frosch hingegen zählt weiterhin als 5 Anträge.',
        BEQUEATHED:
            'Gewinnst du den letzten Stich, gibst du alle deine gewonnenen Stiche der Person zu deiner Linken.',
        SURPRISE_WEDDING:
            'Wer einen Stich beginnt, spielt die erste Karte verdeckt und sagt nur die Farbe der gespielten Karte an. Erst wenn alle eine Karte ausgespielt haben, wird die verdeckte Karte umgedreht und geprüft, wer den Stich gewonnen hat.\n\nMulan und die jüngere Stiefschwester können die erste Karte des Stichs nur gegen eine Karte der gleichen Farbe tauschen.',
        ITS_2_DRAFTY_IN_HERE:
            'Vor dem ersten Stich wählt ihr alle je 2 Karten aus eurer Hand, legt diese verdeckt vor euch ab und gebt die restlichen Karten an die Person zu eurer Linken. Wiederholt das mit den Karten, die ihr von rechts bekommen habt, bis ihr keine Karten mehr weitergeben könnt. Nehmt dann alle Karten vor euch auf die Hand und beginnt die Runde.',
        POISONED_GIFT:
            'Zu Beginn der Runde legen alle je eine Karte verdeckt auf einen gemeinsamen Stapel. Legt die Hilfskarte Vergiftetes Geschenk auf diesen Stapel und gebt ihn der Person, die den ersten Stich beginnen wird. Gewinnt die Person, die den Stapel hat, einen Stich, gibt sie den Stapel mit dem vergifteten Geschenk an eine beliebige andere Person. Am Ende der Runde zählt der Stapel wie ein gewonnener Stich für die Person, die ihn in dem Moment besitzt.',
        SECRET_BID:
            'Vor dem ersten Stich, nach der Weitergabe der Karten, legt ihr alle je eine Karte aus eurer Hand verdeckt unter eure Prinzessinnen-Karte. Dies darf, wenn möglich, kein Prinz oder der Frosch sein. Erst am Ende der Runde, nach dem letzten Stich, deckt ihr eure Karte auf. Entspricht die Zahl auf der Karte der Anzahl eurer gewonnenen Stiche in dieser Runde, ignoriert ihr alle erhaltenen Anträge und wertet stattdessen -1 Antrag für jeden gewonnenen Stich. Andernfalls wertet ihr wie gewohnt die erhaltenen Anträge.',
        SUM_ENCHANTED_EVENING:
            'Vor dem ersten Stich, nach der Weitergabe der Karten, legt ihr alle gleichzeitig je eine Karte mit Wert kleiner als 8 aus eurer Hand auf den Tisch. Addiert die Werte dieser Karten zur Zielsumme und legt die Karten dann beiseite. Sie werden in dieser Runde nicht mehr benötigt. Während jedes Stichs addiert ihr nun die Werte der in diesem Stich gespielten Karten. Überschreitet eine Person mit ihrer ausgespielten Karte die Zielsumme, gewinnt sie den Stich. Überschreitet die Summe der Werte im Stich die Zielsumme nicht, überprüft ihr wie gewohnt, wer den Stich gewonnen hat. Hat mindestens eine Person nach der Weitergabe der Karten keine Karte mit Wert kleiner als 8, beginnt ihr diese Runde neu. Mischt alle Karten und teilt sie neu aus.\n\nSchneewittchen kann während eines Stichs wie gewohnt ihre Fähigkeit nutzen und den Wert einer Karte zu 0 machen, um die Zielsumme nicht zu überschreiten. Mulan, die Herzkönigin und die jüngere Stiefschwester hingegen können ihre Fähigkeiten nicht einsetzen um zu verändern, wer die Zielsumme in einem Stich überschritten hat. Sie können ihre Fähigkeiten aber einsetzen, wenn der Stich nach den gewohnten Regeln verteilt wird.',
    },
    en: {},
};

/**
 * The rule of a Round Card in the reader's language, or null when there is none to show: no card
 * picked yet, or a language whose rules are not written yet.
 */
export function roundCardRuleText(card: RoundCard | null, locale: Locale): string | null {
    if (card === null) return null;
    return RULE_TEXTS[locale][card] ?? null;
}
