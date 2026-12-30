package io.github.idklevi.maasam;

/** The widgets, in the order of the gallery. Sizes are those of the previews, in dp. */
enum Style {
    MONTH(Widgets.Month.class, "Month", "Every day with its events", 360, 366),
    UP_NEXT(Widgets.UpNext.class, "Up Next", "Today and what follows", 170, 170),
    MINI_MONTH(Widgets.MiniMonth.class, "Mini Month", "The month at a glance", 170, 170),
    UP_NEXT_WIDE(Widgets.UpNextWide.class, "Up Next Wide", "Today beside the days ahead", 360, 170),
    TODAY(Widgets.Today.class, "Today", "The date, the month and what's next", 360, 366),
    LIST(Widgets.Agenda.class, "List", "Your coming events, day by day", 360, 290),
    DAY(Widgets.Day.class, "Day", "Today, hour by hour", 360, 366),
    MONTH_NEXT(Widgets.MonthNext.class, "Month + Up Next", "The full month over your next events", 360, 540);

    final Class<? extends Widgets> provider;
    final String title, about;
    final int width, height;

    Style(Class<? extends Widgets> provider, String title, String about, int width, int height) {
        this.provider = provider;
        this.title = title;
        this.about = about;
        this.width = width;
        this.height = height;
    }

    boolean small() { return width < 250; }

    static Style of(Class<?> provider) {
        for (Style s : values()) if (s.provider == provider) return s;
        throw new IllegalArgumentException(provider.getName());
    }
}
