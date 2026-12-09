# Mittag

A private games app for circles of card players who know each other, such as a lunch
group at work: they record the games they play and follow their own history and stats.
The product is called Blattform; `mittag` is its code name.
Tichu rules terms are in the
[Tichu Rules glossary](../tichu-core/GLOSSARY.md).

## Language

### Circles & people

**Circle**:
A group of people who play together and share one history: every Play
belongs to exactly one Circle. A deployment hosts any number of Circles.
_Avoid_: group, club, tenant

**Circle Membership**:
A Player's place in one Circle, which makes them pickable there. Archiving a
membership hides the Player from that Circle's pickers but keeps their history; it
leaves their other Circles untouched.
_Avoid_: member, roster entry

**Player**:
A person who plays, with a name unique across all Circles; names that differ only in
case or spacing count as the same. Takes part in any number of Circles through Circle
Memberships; renaming keeps their history.
_Avoid_: user, member, account

**Guest**:
A name typed into a seat for one Play, standing for someone who is not a Player. Has no
identity beyond that Play and never appears in any statistic, whatever the Game Type.
Within a Play, no two Guests share a name and no Guest is named like a Player of the
Circle.
_Avoid_: guest player, placeholder player, anonymous

**Account**:
A login, linked to one or more Players, e.g. one person and their family members. Only
the linked Account sees a Player's statistics across Circles. It reaches every Circle
where it is a Circle Admin or one of its Players has a Circle Membership, without that
Circle's Shared Login. Comes to exist only through an Account Invite, except an Owner.
_Avoid_: user, admin, player

**Account Invite**:
A single-use link that the Owner or a Circle Admin hands to someone so they can create
an Account. The issuer picks the Player or Players it links to; there is no open
sign-up and no self-claiming of a Player.
_Avoid_: invitation, sign-up link, admin invite (turnier's term)

**Owner**:
An Account that runs the deployment and exists because the configuration names it, not
through an Account Invite. The configuration names one at a time; an Account it named
earlier stays an Owner. It reaches
every Circle without that Circle's Shared Login, whether or not it is a Circle Admin there.
_Avoid_: superadmin, root

**Circle Admin**:
An Account that manages a Circle: its Shared Login, its Circle Memberships and merging
duplicate Players. Whoever creates a Circle becomes one, and any Circle Admin may make
another; a Circle always keeps at least one.
_Avoid_: owner (the deployment role), moderator

**Shared Login**:
A Circle's own address and shared password, for anyone at the table without an
Account: it lets them enter Plays and see everything in that Circle, but not change
or delete past Plays.
_Avoid_: guest access, guest login, table access

### Play

**Game Type**:
A kind of game the app can record, such as Tichu or Rebel Princess. Every Circle can
record every Game Type; each one has its own rules and its own words for what is played.
_Avoid_: game (a Tichu Game is one deal), mode

**Play**:
One recorded game of any Game Type in a Circle, with who took part and when. A Tichu
Standalone Game is a Play, and so is a whole Tichu Match and a Rebel Princess Play. A Play
exists from the moment it starts and may stay in progress while more is added to it (a Rebel
Princess Play gains Rounds); each Game Type decides when its Play is finished.
_Avoid_: session, record, entry

**Correction**:
A change to a recorded Play by any Account that reaches the Play's Circle, made in place
and stamped with who changed it and when.
_Avoid_: edit, override

**Rematch**:
Starting a new Play of the same Game Type with the line-up of the Circle's latest
finished one, offered only while that Play's last activity is within the last two hours.
After a Match, the line-up is that of its first Game.
_Avoid_: replay, revenge, same teams

### Tichu

**Game**:
One deal of Tichu in a Circle, as defined by the Tichu Rules glossary, with its own
line-up. A Standalone Game is a Play on its own; a Game within a Match belongs to the
Match's Play.
_Avoid_: hand, round, play (the cross-Game-Type term)

**Standalone Game**:
A Game that belongs to no Match: the default when people simply play a few deals in
whatever line-up is at the table.
_Avoid_: loose hand, single game

**Match**:
A series of Games between two Sides, played until a Side reaches the Target; one Play
that stays in progress while it gains Games. Ends
**Won**, as a **Draw** (players chose to stop on a tie) or **Abandoned** (stopped
before the Target, with no winner). Abandoning a Match before its first Game discards
it: nothing was played, so it leaves no Play behind.
_Avoid_: series, game (a Game is one deal)

**Side**:
One of a Match's two halves. Its line-up may change between Games when a Player or
Guest substitutes, so each Game records who played; a Match win credits everyone who
played for the winning Side.
_Avoid_: team (a Team is a pair of Players)

**Target**:
The total of Game Scores a Side must reach to win a Match, typically 500 or 1000.
When both Sides reach it in the same Game, the higher total wins; on a tie the players
choose a Draw or another Game.
_Avoid_: goal, limit, target points

**Team**:
Two Players who played together in a Game, regardless of when or in which Match. Not
created or named; it exists through the Games the pair played.
_Avoid_: pair, partnership, side

### Rebel Princess

**Rebel Princess Play**:
A Play of Game Type Rebel Princess: Rounds, usually five, until the table finishes it.
The fewest Proposals per Round played wins; a tie goes to whoever had the most Rounds
with zero or fewer Proposals, and is otherwise a shared win. Ends Finished, or
Abandoned once it has Rounds.
_Avoid_: Rebel Princess Game, game (a Tichu Game is one deal), match

**Round**:
One deal of Rebel Princess within a Rebel Princess Play, played under one Round Card and
recording each seated player's Proposals. Who sits in may change from one Round to the
next, and so may the number of players.
_Avoid_: game, hand, deal

**Round Card**:
The card that gives a Round its special rule, and with it which Proposal totals the
Round can have. Known by its name, because editions print different letters on the
same card.
_Avoid_: round modifier, fairy-tale card

**Beschiss**:
A per-Round flag meaning "someone cheated — sort of": the loose, playful accusation
at the table, not a formal ruling. Set when entering the Round; carries no scoring
consequence, so no standing changes because of it.
_Avoid_: cheating (too grave), foul

**Proposal**:
The unit Rebel Princess counts: each Prince taken is one, the Frog five, unless the
Round Card says otherwise. Fewer is better, and a Round can bring a negative number.
_Avoid_: points, score, Antrag

**Princess**:
The character a player plays, with a power usable once per Round. Recording it is
optional; once recorded it stays for the player's next Rounds until changed.
_Avoid_: character, role
