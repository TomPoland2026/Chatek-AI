package pl.chatek.ai;
import java.util.*;
public class HistoryTest {
 static void check(boolean b,String m){if(!b)throw new AssertionError(m);}
 public static void main(String[] args)throws Exception{
    check(HistoryIndex.matches("Historia Łodzi – początki miasta","lodz poczatki"),"polskie znaki");
    check("lodz".equals(HistoryIndex.command("Szukaj w całej historii Łódź")),"polecenie");
    check(HistoryIndex.command("Szukaj historii Polski")==null,"wyszukiwanie w sieci");
    check(HistoryResearch.historical("Cała historia Polski"),"historia");
    check(HistoryResearch.whole("Cała historia Polski"),"pełna historia");
    check(HistoryResearch.primary("Cała historia Polski").equals("historia Polski"),"zapytanie");
    String html="<p>Pierwszy akapit opisuje początki państwa i zawiera dostatecznie długą informację.</p><h2>Średniowiecze</h2><p>W tej epoce ukształtowały się ważne instytucje i rozwijały się miasta.</p><h2>Nowożytność</h2><p>Kolejna epoka obejmuje istotne przemiany i wydarzenia, które zmieniły kraj.</p><h2>Przypisy</h2><p>Ten fragment jest wyłącznie listą przypisów i nie powinien się pojawić.</p>";
    List<HistoryResearch.Chapter> c=HistoryResearch.chapters(html);
    check(c.size()==3,"rozdziały");
    check(HistoryResearch.timeline(c,true).contains("Nowożytność"),"kolejne epoki");
    check(!HistoryResearch.fullText(c).contains("wyłącznie listą"),"bez przypisów");
    Store.Message m=new Store.Message(false,"Łódź 1423","Historia Łodzi",Collections.singletonList(new Source("Źródło","https://example.com","fragment","Test")));
    check(HistoryIndex.matches(HistoryArchive.searchable(m),"lodz zrodlo"),"indeks odpowiedzi i źródeł");
    check(HistoryArchive.decode(HistoryArchive.json(m)).sources.size()==1,"serializacja");
    System.out.println("HistoryTest: 11 OK");
 }
}
