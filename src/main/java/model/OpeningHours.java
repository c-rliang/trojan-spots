package model;

// One row of the LocationHours table: when a location is open on one day of the week.
public class OpeningHours {
	private int dayOfWeek;    // 0 = Sunday ... 6 = Saturday
	private String openTime;  // "HH:mm"
	private String closeTime; // "HH:mm"; "24:00" is midnight, later values (e.g. "26:00") run past midnight

	public OpeningHours() {}

	public OpeningHours(int dayOfWeek, String openTime, String closeTime) {
		this.dayOfWeek = dayOfWeek;
		this.openTime = openTime;
		this.closeTime = closeTime;
	}

	public int getDayOfWeek() { return dayOfWeek; }
	public void setDayOfWeek(int dayOfWeek) { this.dayOfWeek = dayOfWeek; }

	public String getOpenTime() { return openTime; }
	public void setOpenTime(String openTime) { this.openTime = openTime; }

	public String getCloseTime() { return closeTime; }
	public void setCloseTime(String closeTime) { this.closeTime = closeTime; }
}
