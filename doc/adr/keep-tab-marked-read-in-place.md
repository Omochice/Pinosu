# Keeping a Tab Marked Read in Place

Date: 2026-12-30

## Status

Accepted

Amends [Marking the Tab on Screen Read at Once](mark-tab-read-at-once.md)

Amends [Keeping a Feed Item Marked Read in Place](keep-feed-item-marked-read-in-place.md)

## Context

The timeline hides read items unless the user asks to see them.
[Keeping a Feed Item Marked Read in Place](keep-feed-item-marked-read-in-place.md) made an item marked read dim where it is until the timeline is next loaded, as an opened item does.
It left the action that marks the whole tab on screen read as it was, to be revisited if the owner asked for it to behave the same.
That action still took its items out of the timeline at the tap, as [Marking the Tab on Screen Read at Once](mark-tab-read-at-once.md), Decision 4 (A marking the device fails to store is not reported) records.

In use, the items vanishing at the tap bothered the owner, who asked for the action to behave like opening an item or marking one read.

This ADR exists so that the change stays visible next to the ADRs it amends.

## Decision

### 1. The items of a tab marked read stay in place until the next load

#### Original Design

Marking the tab on screen read takes its items out of the timeline at once.

#### Revised Design

Marking the tab on screen read dims its items where they are, and they leave when the timeline is next loaded.
The same holds for the timeline of one feed, which offers the same action.
The marking is still shown before it is stored, can still be undone right after it, and a failure to store it is still not reported.

#### Rationale

The original design followed marking one item, which took the item out at once back then.
Once one item stayed in place, the action for the tab was the only way of reading on the timeline that made items vanish.
Treating every way alike leaves one rule to learn, and lets the user see what the tap marked while it can still be undone.

### Not Decided Here

- Marking a feed read from the list of subscribed feeds: those items are gone when the user returns to the timeline, because they are read on another screen and the timeline reads the read state again. This is revisited if the owner asks for it.

## Consequences

### Positive

- The timeline does not empty under the user, so they keep their place and see what was marked.
- Opening an item, marking one read, and marking the tab read all behave the same.

### Negative

- Clearing a tab takes one more step, because the dimmed items stay until the timeline is loaded again.
- The notice that every item is read no longer appears right after the tab is marked read.

### Mitigations

- Pulling to refresh, or showing read items and hiding them again, takes the read items out.
- The dimmed items, the snackbar offering to undo, and the action becoming disabled tell the user that the marking took effect.

## References

- [Hiding Read Feed Items](hide-read-feed-items.md)
- [A Timeline of One Feed Opened from the Subscription List](single-feed-timeline.md)
