package com.gomusic.next;
import java.util.*;
import java.util.regex.*;

final class Lrc {
    static final class Line {
        final long ms;
        final String text;
        Line(long ms,String text){this.ms=ms;this.text=text;}
    }
    private static final Pattern TIME=Pattern.compile("\\[(\\d{1,3}):([0-5]\\d)(?:[.:](\\d{1,3}))?\\]");
    private static final Pattern OFFSET=Pattern.compile("(?im)^\\s*\\[offset:\\s*([+-]?\\d{1,9})\\s*\\]");
    static ArrayList<Line> parse(String input){
        ArrayList<Line> output=new ArrayList<>();
        if(input==null)return output;
        Matcher offsetMatcher=OFFSET.matcher(input);
        long offset=offsetMatcher.find()?Long.parseLong(offsetMatcher.group(1)):0;
        for(String raw:input.split("\\r?\\n")){
            String row=raw.replace("\uFEFF","").trim();
            Matcher m=TIME.matcher(row);
            ArrayList<Long> times=new ArrayList<>();int end=0;
            while(m.find()){
                if(m.start()!=end)break;
                long ms=Long.parseLong(m.group(1))*60000+Long.parseLong(m.group(2))*1000;
                String f=m.group(3);if(f!=null)ms+=Long.parseLong((f+"000").substring(0,3));
                times.add(Math.max(0,ms+offset));end=m.end();
            }
            String words=row.substring(end).trim();
            for(long t:times)output.add(new Line(t,words));
        }
        output.sort(Comparator.comparingLong(x->x.ms));return output;
    }
    static int active(List<Line> lines,long ms){
        int lo=0,hi=lines.size()-1,best=-1;
        while(lo<=hi){int mid=lo+(hi-lo)/2;if(lines.get(mid).ms<=ms){best=mid;lo=mid+1;}else hi=mid-1;}
        return best;
    }
}
