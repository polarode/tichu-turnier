import { describe, expect, it } from 'vitest';

import type { ListedPlay } from '@/domain/play.domain.ts';
import { dayLabel, groupByDay } from '@/features/plays/day-groups.ts';
import { CATALOGS } from '@/shared/i18n/catalog.ts';
import type { TranslationKey } from '@/shared/i18n/catalogs/en.ts';
import type { Locale } from '@/shared/i18n/locale.ts';

/** Local-time constructors keep every expectation independent of the zone the tests run in. */
const NOW = new Date(2026, 10, 30, 12, 0);

function play(playId: string, startedAt: Date): ListedPlay {
    return {
        playId,
        gameType: 'TICHU',
        startedAt,
        lastActivityAt: startedAt,
        participants: [],
        details: null,
    };
}

const tFor = (locale: Locale) => (key: TranslationKey) => CATALOGS[locale][key];

describe('groupByDay', () => {
    it('groups Plays by their local calendar day and keeps the input order, newest first', () => {
        const groups = groupByDay([
            play('late-today', new Date(2026, 10, 30, 9, 15)),
            play('early-today', new Date(2026, 10, 30, 0, 5)),
            play('yesterday', new Date(2026, 10, 29, 22, 5)),
        ]);

        expect(groups.map((group) => group.day)).toEqual([
            new Date(2026, 10, 30),
            new Date(2026, 10, 29),
        ]);
        expect(groups.map((group) => group.plays.map((item) => item.playId))).toEqual([
            ['late-today', 'early-today'],
            ['yesterday'],
        ]);
    });

    it('groups a Play by its last activity: one started yesterday and changed this morning sits under today', () => {
        const groups = groupByDay([
            {
                ...play('started-yesterday', new Date(2026, 10, 29, 23, 30)),
                lastActivityAt: new Date(2026, 10, 30, 9, 5),
            },
        ]);

        expect(groups.map((group) => group.day)).toEqual([new Date(2026, 10, 30)]);
        expect(groups[0]!.plays.map((item) => item.playId)).toEqual(['started-yesterday']);
    });

    it('puts a Play at 23:59 and one at 00:01 the next night into different days', () => {
        const groups = groupByDay([
            play('next-night', new Date(2026, 10, 29, 0, 1)),
            play('before-midnight', new Date(2026, 10, 28, 23, 59)),
        ]);

        expect(groups.map((group) => group.plays.map((item) => item.playId))).toEqual([
            ['next-night'],
            ['before-midnight'],
        ]);
    });
});

describe('dayLabel', () => {
    it('names today and yesterday in the app language', () => {
        expect(dayLabel(new Date(2026, 10, 30), NOW, 'de', tFor('de'))).toBe('Heute');
        expect(dayLabel(new Date(2026, 10, 30), NOW, 'en', tFor('en'))).toBe('Today');
        expect(dayLabel(new Date(2026, 10, 29), NOW, 'de', tFor('de'))).toBe('Gestern');
        expect(dayLabel(new Date(2026, 10, 29), NOW, 'en', tFor('en'))).toBe('Yesterday');
    });

    it('shows an older day of this year as weekday, day and month', () => {
        expect(dayLabel(new Date(2026, 10, 24), NOW, 'de', tFor('de'))).toBe('Di., 24. Nov.');
        expect(dayLabel(new Date(2026, 10, 24), NOW, 'en', tFor('en'))).toBe('Tue 24 Nov');
    });

    it('adds the year to a day of an earlier year', () => {
        expect(dayLabel(new Date(2025, 10, 24), NOW, 'de', tFor('de'))).toBe('Mo., 24. Nov. 2025');
        expect(dayLabel(new Date(2025, 10, 24), NOW, 'en', tFor('en'))).toBe('Mon, 24 Nov 2025');
    });
});
