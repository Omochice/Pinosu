# A Timeline of One Feed Opened from the Subscription List

Date: 2026-12-02

## Status

Accepted

## Context

The timeline merges the items of every subscribed feed, and its category tabs narrow it to the feeds filed under one category.
Nothing narrowed it to a single feed, and the list of subscribed feeds offered no way into a feed's articles.

The owner asked to tap a feed's title in the subscription list and see only that feed's timeline, looking like the current timeline.

The timeline already carries decisions about read items that a view of one feed has to keep: read items are hidden unless the user chose to see them, as [Hiding Read Feed Items](hide-read-feed-items.md) decided, and the tab on screen can be marked read at once and undone, as [Marking the Tab on Screen Read at Once](mark-tab-read-at-once.md) decided.
The read state lives on the device, so whatever is read in one view has to show as read in the other.

## Alternatives Considered

### Option 1: Filter the timeline by feed

Tapping a feed in the subscription list returns to the timeline narrowed to that feed.

#### Pros

- One timeline screen holds every view of the articles.

#### Cons

- A feed filter stacks a second axis over the category tabs, so the timeline would have to decide what each tab shows while a feed is chosen and how the user leaves the filter.
- The action that marks the tab on screen read was scoped to the tab; a filter on top of the tab reopens what that action covers.
- Back from the narrowed timeline would not return to the subscription list the user came from.

### Option 2: A screen of its own, opened from the subscription list

Tapping a feed in the subscription list opens a timeline of only that feed, and Back returns to the list.

#### Pros

- The timeline and its tabs stay as they are, and the action marking the tab read keeps its meaning.
- What the action marking every unread article read covers is the feed on screen, with nothing else to decide.
- Back leads where the user came from.

#### Cons

- A second screen shows articles, and the two have to agree on what is read.

## Decision

We will open a timeline of one subscribed feed as a screen of its own when the user taps the feed in the subscription list.

### 1. The feed's timeline is its own screen reached from the subscription list

Tapping a subscribed feed opens its timeline, titled with the name the list shows the feed by, and Back returns to the list.
It can be opened in read-only login, and not while the list is changing a feed or marking one read.

#### Rationale

A screen of its own leaves the category tabs and the marking of a tab as they were decided, which a filter over the timeline would reopen.
Viewing publishes nothing, so read-only login has no reason to lose it.
Waiting for a change in progress on the list keeps the screen from loading the feed before the marking is stored, which would show as unread what the user has just marked.

### 2. It looks and acts like the timeline

The screen shows the feed's articles newest first with the same cards, the same list or grid layout, and the same actions on each article, with bookmarking hidden in read-only login.
Its top bar offers the timeline's actions about read items: marking every unread article shown read, with its undo, and the switch between showing and hiding read articles, whose choice is the one every timeline shares.
It has no category tabs, no drawer, and no way to the subscription list beyond Back.
A feed without articles and a feed that cannot be loaded are said in words of their own, with a retry for the latter.

#### Rationale

The owner asked for the look of the current timeline, and an article should behave the same wherever it is shown.
The tabs, the drawer and the way to the subscription list belong to the timeline of every feed; on a screen of one feed opened from the list they would have nothing to narrow or would lead back to where the user came from.
The timeline's words for an empty or failed timeline speak of having no feeds and of the subscription list, which do not apply to one feed.

### 3. What is read on either screen shows on the other

A change to the read articles or to the choice of showing them, made on the feed's timeline, makes the timeline of every feed load again when the user returns to it.
The feed's timeline loads the read state when it opens, so a marking made in the subscription list shows on it.
Read articles that left their feeds are forgotten only when the timeline of every feed loads.

#### Rationale

The read state lives on the device, so showing an article unread in one view after reading it in the other would contradict what the user did.
Loading the timeline again on return is how it already follows a change made from the subscription list.
A load of one feed cannot tell whether the read articles of the other feeds left them, so letting it forget them would turn articles the user had read unread.

### Not Decided Here

- Opening a feed's timeline from the timeline of every feed, such as from an article's card: decided if the owner asks for it.
- Showing on the feed's timeline the feeds that failed to load, beyond its own error: not needed while it holds one feed.

## Consequences

### Positive

- The articles of one feed can be read without the others between them.
- The timeline of every feed, its tabs and their marking keep the behavior already decided.
- Reading, marking and the choice of showing read articles stay consistent between the two screens.

### Negative

- Two screens show articles, so a change to how articles are shown has to reach both.
- Any change on the feed's timeline makes the timeline of every feed fetch its feeds again on return, even a change the user undid.
- The title is the name the list showed when the screen opened, so a title the feed renames itself to shows only after the screen is opened again.

### Mitigations

- Both screens are built from the same cards, layouts, read actions and states, so a change to one of them reaches both.
- The fetch on return is answered from the copy of each feed kept on the device while its server says it is current.

## References

- [Hiding Read Feed Items](hide-read-feed-items.md)
- [Marking the Tab on Screen Read at Once](mark-tab-read-at-once.md)
- [Marking a Feed's Items Read at Once](mark-feed-items-read-at-once.md)
