package io.github.shitianyaa.classflow;

public class NewsItem {

    public static final String SOURCE_JWC = "教务处";
    public static final String SOURCE_YOUTH = "校团委";

    public final String title;
    public final String date;
    public final String url;
    public final String source;

    public NewsItem(String title, String date, String url, String source) {
        this.title = title;
        this.date = date;
        this.url = url;
        this.source = source;
    }
}
