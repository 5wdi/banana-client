package com.bananaos.client;

/** What somebody is in our Discord. Only our server says so, and it only knows it from players who linked their account. */
public enum Rank {
	NONE("Player", '\uE000'), MEMBER("Member", '\uE000'), TESTER("Tester", '\uE004'), BOOSTER("Booster", '\uE002'), STAFF("Staff", '\uE003'), OWNER("Owner", '\uE001');

	public final String title;
	/** The banana in our own font. */
	final char banana;

	Rank(String title, char banana) {
		this.title = title;
		this.banana = banana;
	}

	/** Your own. The last one is kept, so the colors don't change while the server can't be reached. */
	public static Rank yours() {
		return byName(ClientSettings.pick("rank"));
	}

	public static Rank byName(String name) {
		for (Rank rank : values()) {
			if (rank.name().equalsIgnoreCase(name)) {
				return rank;
			}
		}
		return NONE;
	}

	/** Whether that is enough for something. The staff can use everything but what the owners have. */
	public boolean has(Rank needed) {
		return this == needed || this.ordinal() >= STAFF.ordinal() && this.ordinal() >= needed.ordinal() || needed.ordinal() <= MEMBER.ordinal() && this.ordinal() >= needed.ordinal();
	}
}
