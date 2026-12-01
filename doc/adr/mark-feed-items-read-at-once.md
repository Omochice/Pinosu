# Marking a Feed's Items Read at Once

Date: 2026-11-29

## Status

Accepted

Amended by [Marking the Tab on Screen Read at Once](mark-tab-read-at-once.md)

## Context

[Hiding Read Feed Items](hide-read-feed-items.md) starts every item of a feed unread, so that a new subscription does not open empty, and left marking every item read at once undecided until a backlog proved tedious.

It did on the first use on a device.
A newly subscribed feed put every item it carries into the timeline as unread, and the only way to clear them was to mark them one at a time.
The owner asked for a way to mark them all read where feeds are added.

The read state lives on the device and an item is identified within its feed, so clearing a backlog needs the items the feed carries at that moment.

## Alternatives Considered

### Option 1: Mark the existing items read when subscribing

A choice in the dialog that adds a feed.

#### Pros

- Nothing more to press after adding a feed.

#### Cons

- It cannot clear a feed that is already subscribed.
- The choice has to be made before the user has seen what the feed holds.

### Option 2: Mark everything in the timeline read

An action on the timeline for the tab on screen.

#### Pros

- One action clears every feed.

#### Cons

- It also marks the items of feeds the user is still reading, when the backlog comes from one new feed.

### Option 3: Mark one feed read from the list of subscribed feeds

An action on each feed in the list where feeds are added and removed.

#### Pros

- It works for a new feed and for one subscribed long ago.
- It touches only the feed it is pressed on.

#### Cons

- One more press after adding a feed.

## Decision

We will let the user mark every item a feed carries as read with one action on that feed in the list of subscribed feeds, and undo it right after.

### 1. One action per feed, where feeds are managed

#### Rationale

The backlog that prompted this comes from a single new feed, so the action belongs to a feed and not to the whole timeline.
Placing it on the feed in the list, instead of in the dialog that adds a feed, lets it clear a feed at any time, including one subscribed before this existed.

### 2. The marking can be undone right after it

#### Rationale

The action hides many items at once and sits beside the actions that change and remove a feed, so a slip costs more than marking one item by mistake.
Undoing takes back only the items this action marked, so an item read earlier stays read.

### Not Decided Here

- Marking the whole timeline or a whole category read: decided if clearing feed by feed proves tedious.
- Marking a read item unread again, beyond undoing a marking right after it: as in [Hiding Read Feed Items](hide-read-feed-items.md), decided when a user asks for it.

## Consequences

### Positive

- A new subscription can be cleared in one action, so only what the feed publishes afterwards shows up.
- A feed left unread for a long time can be cleared the same way.

### Negative

- The items to mark are the ones the feed carries now, so the action needs the feed or the copy of it kept from an earlier fetch.
- Once the undo is gone, the items can be brought back only by showing read items, not marked unread.
- Items the feed publishes between the marking and the next load of the timeline are not covered.

### Mitigations

- When the feed cannot be reached, the copy kept from an earlier fetch is used, which is the copy the timeline shows then; when there is none, the user is told and nothing is marked.
- The timeline can be switched to show read items, where the marked items remain reachable.
- Items published later are new to the user and show as unread, which is what the timeline is for.

## References

- [Hiding Read Feed Items](hide-read-feed-items.md)
- [RSS Feed Subscription Storage and Unread Determination](rss-feed-subscription-and-unread.md)
