# Keeping a Feed Item Marked Read in Place

Date: 2026-12-06

## Status

Accepted

Amends [Hiding Read Feed Items](hide-read-feed-items.md)

Amended by [Keeping a Tab Marked Read in Place](keep-tab-marked-read-in-place.md)

## Context

[Hiding Read Feed Items](hide-read-feed-items.md) hides read items from the timeline unless the user asks to see them.
Its Decision 1 (Read items are hidden from the timeline) treats the two ways an item becomes read differently.
An item read by opening it stays in the timeline, dimmed, until the timeline is next loaded.
An item marked read with the action on the item leaves the timeline at once, and the marking can be undone right after it.

In use, the item vanishing at the tap was not what the owner wanted.
The owner asked that marking an item read dim it in place, the same as an item that has been opened, instead of taking it out at once.

This ADR exists so that the change to that rule stays visible next to the ADR it amends.

## Decision

### 1. An item marked read stays in place until the next load

#### Original Design

An item marked read by hand leaves the timeline at once, and that marking can be undone right after it.

#### Revised Design

An item marked read by hand is dimmed and stays where it is until the timeline is next loaded, as an item read by opening it does.
The marking can still be undone right after it.

#### Rationale

The original design assumed that the user marks an item in order to clear it, so that leaving at once is what the user wants.
In practice the item disappearing under the finger made the list move and left no sign of what had just been marked.
Treating both ways of reading an item alike keeps the list still while the user works through it, and the next load still clears every read item.

### Not Decided Here

- Marking every unread item of the tab on screen read at once: it still hides those items at once, as [Marking the Tab on Screen Read at Once](mark-tab-read-at-once.md) decided, and is revisited if the owner asks for it to behave like the action on one item.

## Consequences

### Positive

- The list does not move when an item is marked read, so the user keeps their place.
- An item marked by mistake stays visible, so the mistake is noticed and easy to undo.

### Negative

- Items marked read keep taking up space in the timeline until it is loaded again, so a long session leaves more dimmed items between the unread ones.

### Mitigations

- Pulling to refresh loads the timeline again, which takes every read item out unless the user chose to see them.
- Showing read items and hiding them again takes every read item out without loading the timeline.

## References

- [Hiding Read Feed Items](hide-read-feed-items.md)
- [Marking the Tab on Screen Read at Once](mark-tab-read-at-once.md)
