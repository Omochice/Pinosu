# Marking the Tab on Screen Read at Once

Date: 2026-12-01

## Status

Accepted

Amends [Marking a Feed's Items Read at Once](mark-feed-items-read-at-once.md)

Amended by [Keeping a Tab Marked Read in Place](keep-tab-marked-read-in-place.md)

## Context

[Marking a Feed's Items Read at Once](mark-feed-items-read-at-once.md) let the user mark every item of one feed read from the list of subscribed feeds.
It considered an action on the timeline that marks everything in the tab on screen read, and rejected it because it also marks the items of feeds the user is still reading when the backlog comes from one new feed.
It left marking the whole timeline or a whole category read undecided until clearing feed by feed proved tedious.

The owner then asked for a button at the top of the Feeds screen that marks items read.
Until then, clearing the timeline took one action per item, or one action per feed on another screen.

The read state lives on the device, every item starts unread, and the timeline hides read items unless the user asks to see them, as [Hiding Read Feed Items](hide-read-feed-items.md) decided.
An item marked read by hand leaves the timeline at once and can be undone right after.

This ADR exists so that the reversal of the rejected option stays visible next to the ADR that rejected it.

## Decision

We will let the user mark every unread item of the tab on screen read with one action at the top of the timeline, and undo it right after.

### 1. The timeline can be marked read at once, for the tab on screen

#### Original Design

Marking items read at once was offered only per feed, in the list of subscribed feeds.
An action on the timeline was rejected because it would also mark the feeds the user is still reading.

#### Revised Design

An action at the top of the timeline marks every item the tab on screen shows and the user has not read.
The tab of every feed clears the whole timeline, and a category tab clears only that category.
The action per feed stays as it was.

#### Rationale

The rejected option's cost was marking more than the user meant, and two things bound it.
The tab on screen sets the scope, so a user still reading one category clears the others from their tabs and leaves it alone.
The marking can be undone right after, so a tap that took more than intended can be taken back while its snackbar shows.
The action per feed remains for the backlog that comes from one new feed, which the earlier ADR was about.

### 2. Undoing takes back only what this marking marked

#### Original Design

Undoing marking a feed read takes back only the items that marking marked.

#### Revised Design

The same holds for the tab: undoing takes back only the items of the tab that were unread, so an item read earlier stays read.
An item the user opens while the undo is offered leaves the offer, and the rest of the marking stays undoable.

#### Rationale

The action marks many items at once, so an undo that turned earlier reads unread would bring back items the user had finished with.
An article opened in between has been read, so undoing the marking afterwards would be wrong for it, while dropping the whole offer would take away the undo of every other item.

### 3. The action is disabled when the tab has nothing unread

#### Original Design

Not decided, since there was no action on the timeline.

#### Revised Design

The action stays in the top bar and is disabled while the tab on screen shows nothing unread, including while the timeline loads or failed to load.
While the pages of the category tabs move, from a tap on a tab or a swipe until the page on screen is the selected tab, the action keeps its look and ignores taps.
It is offered in read-only login as well.

#### Rationale

Disabling won over hiding because hiding would move the actions beside it each time a tab becomes all read, so a tap aimed at one of them could land on another, and a disabled action still tells the user it exists.
While the pages move, the tab the action marks and the page on screen can differ, so a tap then is ignored rather than marking a tab the user is not looking at, and the action is not disabled because disabling it made it flash on every tab switch.
Read state stays on the device and publishes nothing, so read-only login has no reason to lose it, as with the switch that shows read items.

### 4. A marking the device fails to store is not reported

#### Original Design

Marking one item read does not report a failure to store it, because the item shows as unread again once the timeline loads.
Marking a feed read reports such a failure, because it shows nothing until the device has stored it.

#### Revised Design

Marking the tab read follows marking one item: its items leave the timeline at once, and a failure to store them is not reported.

#### Rationale

The marking is shown before it is stored, so that the timeline answers the tap at once, as marking one item does.
By the time a failure is known the user has moved on, and reporting it would need an action the user cannot take on the device's storage.
The next load shows the items as the device holds them, which is the same recovery as for one item.

### Not Decided Here

- Marking a read item unread again, beyond undoing a marking right after it: as in [Hiding Read Feed Items](hide-read-feed-items.md), decided when a user asks for it.
- Asking for confirmation before marking a tab read: decided if the undo proves too easy to miss.

## Consequences

### Positive

- A backlog across many feeds clears in one tap on the timeline.
- A category can be cleared without touching the others.
- A slip is undone in the same snackbar as marking one item.

### Negative

- One tap can mark many items, and the undo lasts only as long as its snackbar.
- When the device fails to store the marking, the user is not told and the items show up again on the next load.
- Items the timeline did not load, such as those of a feed that could not be fetched or published since the last load, are not covered.

### Mitigations

- The snackbar of a marking of several articles says how many it took, and the timeline can be switched to show read items, where the marked items remain reachable.
- Items the device failed to store as read come back as unread on the next load instead of being lost, and the action marks them again.
- Items that were not loaded are new to the user and show as unread once they load, which is what the timeline is for.

## References

- [Marking a Feed's Items Read at Once](mark-feed-items-read-at-once.md)
- [Hiding Read Feed Items](hide-read-feed-items.md)
