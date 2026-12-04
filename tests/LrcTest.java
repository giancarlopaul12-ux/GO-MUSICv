package com.gomusic.next;
import java.util.*;
public final class LrcTest {
    static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    public static void main(String[] args){
        List<Lrc.Line> lines=Lrc.parse("[ar:Test]\n[00:05.50]Second\n[00:01.250][00:09.5]First\n");
        check(lines.size()==3,"multiple timestamps");
        check(lines.get(0).ms==1250&&lines.get(1).ms==5500&&lines.get(2).ms==9500,"sort and fraction precision");
        check(Lrc.active(lines,1249)==-1,"before first line");
        check(Lrc.active(lines,5500)==1,"exact boundary");
        check(Lrc.active(lines,9999)==2,"after last line");
        lines=Lrc.parse("[offset:+250]\n[00:00.01]A\n[00:01]B\n[00:03]\n");
        check(lines.size()==3&&lines.get(0).ms==260&&lines.get(1).ms==1250,"offset");
        check(lines.get(2).text.isEmpty(),"instrumental gap");
        check(Lrc.parse("[00:99]bad").isEmpty(),"invalid seconds");
        check(Lrc.parse(null).isEmpty(),"null input");
        System.out.println("LRC tests passed");
    }
}
