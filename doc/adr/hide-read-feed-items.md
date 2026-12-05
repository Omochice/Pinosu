# Hiding Read Feed Items

Date: 2026-11-29

## Status

Accepted

Amends [RSS Feed Subscription Storage and Unread Determination](rss-feed-subscription-and-unread.md)

Amended by [Keeping a Feed Item Marked Read in Place](keep-feed-item-marked-read-in-place.md)

## Context

The feed timeline shows every item of every subscribed feed each time it loads, whether or not the user has already read it.
Items the user is done with stay between the ones still to read, and the user asked for read items to stop being shown.

[RSS Feed Subscription Storage and Unread Determination](rss-feed-subscription-and-unread.md) decided that each item is read or unread and that this state stays on the device, but it did not decide what the timeline does with it, and the state was never built.
Building it together with hiding showed that two of its rules do not hold once read items are hidden.

It starts the items present at the first fetch of a feed as read.
With read items hidden, a feed the user has just subscribed to would show nothing until it publishes something new.
The same would happen to every subscribed feed on the first load after the read state is introduced, on a second device, and after logging in again.

It also marks an item read when the user bookmarks it.
With read items hidden, bookmarking an item to read it later would take it out of the timeline.

This ADR exists so that the change to those rules stays visible next to the ADR it amends.

## Decision

We will hide read items from the timeline, and change when an item becomes read so that hiding does not take away items the user has not read.

### 1. Read items are hidden from the timeline

#### Original Design

Read state was decided, but what the timeline shows was not.

#### Revised Design

The timeline shows only unread items unless the user asks it to show every item, and it remembers that choice on the device.
An item read by opening it stays in the timeline until the timeline is next loaded.
An item marked read by hand leaves the timeline at once, and that marking can be undone right after it.

#### Rationale

A switch won over always hiding, because an item read by mistake would otherwise be unreachable in the app.
An opened item stays until the next load so that the list does not move under the user who returns from reading, while an item marked by hand leaves at once because the user marked it in order to clear it.

### 2. Items start unread

#### Original Design

Items present at the first fetch of a feed on a device start as read.

#### Revised Design

Every item starts unread, including the ones present at the first fetch of a feed.

#### Rationale

The original rule kept a new subscription from opening with a backlog, which mattered while read items were still shown.
Once read items are hidden, the same rule makes a new subscription open empty, which hides the feed the user just asked for.
A backlog can be cleared by the user, whereas an empty timeline gives nothing to act on.

### 3. Bookmarking does not mark an item read

#### Original Design

An item becomes read when opened, bookmarked, or marked read.

#### Revised Design

An item becomes read when opened or marked read.
Bookmarking leaves its read state as it is.

#### Rationale

Bookmarking and reading are separate acts.
A user bookmarks an item to keep it, often before reading it, so a bookmark does not say the item was read.
A user who wants a bookmarked item gone can mark it read.

### Not Decided Here

- Marking every item read at once: decided when a backlog proves tedious to clear one item at a time.
- Marking a read item unread again, beyond undoing a marking right after it: the amended ADR still allows it, and how it is offered is decided when a user asks for it.
- Hiding items by age: decided if feeds with long histories fill the timeline.
- Showing how many items are unread: decided as a separate feature.

## Consequences

### Positive

- The timeline holds only what is left to read.
- A new subscription shows its feed at once.
- Bookmarking an item to read later keeps it in the timeline.

### Negative

- A new subscription, a second device, and a login after logout start with every item of the feed unread, and there is no way to mark them all read at once.
- An item opened or marked by mistake disappears from the default timeline.
- A bookmarked item stays in the timeline until it is opened or marked read.

### Mitigations

- Items can be marked read one at a time without opening them, and the timeline is ordered newest first, so a backlog sits below what is new.
- The timeline can be switched to show every item, where read items remain reachable, and a marking by hand can be undone right after it.
- The action that marks an item read sits beside the action that bookmarks it.

## References

- [RSS Feed Subscription Storage and Unread Determination](rss-feed-subscription-and-unread.md)
