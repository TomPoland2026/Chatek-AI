package pl.chatek.ai;
import java.util.*;

public class Assistant19Test {
    static int checks=0;
    static void check(boolean b,String description){if(!b)throw new AssertionError(description);checks++;}
    public static void main(String[] args)throws Exception{
        for(String spoken:Arrays.asList("Busia, opowiedz o Łodzi","Buzia opowiedz o Łodzi","bu sia opowiedz o Łodzi","hej bu zia opowiedz o Łodzi","Busja opowiedz o Łodzi")){
            WakePhrase.Match m=WakePhrase.parse(spoken,"Busia","");
            check(m.found&&m.question.equals("opowiedz o Łodzi"),"Busia variant: "+spoken);
        }
        check(WakePhrase.parse("buzia","Busia").found&&WakePhrase.parse("buzia","Busia").question.isEmpty(),"wake only");
        check(!WakePhrase.parse("opowiedz o Busia","Busia").found,"not triggered mid-sentence");
        check(!WakePhrase.parse("Chatek pogoda","Busia").found,"old name no longer triggers");
        check(WakePhrase.parse("Hej żabka pogoda","Moje hasło","żabka").question.equals("pogoda"),"user alias");
        check(WakePhrase.parse("Jarwis co słychać","Jarvis").found,"phonetic foreign name");
        check(WakePhrase.addAlias("Buzia, busja","buzia").equals("Buzia, busja"),"deduplicated calibration");
        for(String phrase:Arrays.asList("więcej","więcej informacji","opowiedz mi coś więcej","powiedz coś więcej","rozwiń odpowiedź","podaj więcej informacji na ten temat","proszę więcej","możesz powiedzieć więcej","co jeszcze","czytaj dalej","kontynuuj","jeszcze coś","przeczytaj zapisaną treść","masz więcej informacji")){
            FollowUpCommand.Request r=FollowUpCommand.parse(phrase);
            check(r!=null&&r.topic.isEmpty(),"more phrase: "+phrase);
        }
        check(FollowUpCommand.parse("więcej o historii Łodzi").topic.equals("historii Łodzi"),"topic preserves diacritics");
        check(FollowUpCommand.parse("opowiedz więcej o Warszawie").topic.equals("Warszawie"),"natural topical follow-up");
        check(FollowUpCommand.parse("więcej o drugiej").position==1,"indexed follow-up");
        check(FollowUpCommand.accepts("więcej wiadomości"),"continue news");
        check(!FollowUpCommand.accepts("potrzebuję więcej pieniędzy"),"no arbitrary ambient query");
        check(!FollowUpCommand.accepts("czy więcej osób mieszka w Polsce"),"not a continuation");
        Source source=new Source("Łódź","https://example.pl/lodz","", "Wikipedia • artykuł",
            "Łódź jest miastem w środkowej Polsce. Łódź otrzymała prawa miejskie w 1423 roku. Łódź rozwinęła się jako ośrodek przemysłu włókienniczego. W Łodzi działa wiele instytucji kulturalnych i muzeów. Na terenie Łodzi znajduje się także wiele zabytkowych budynków. Łódź posiada rozbudowany system komunikacji miejskiej.",1);
        List<Source> refs=Collections.singletonList(source);
        List<String> prior=new ArrayList<>(Collections.singletonList("Łódź jest miastem w środkowej Polsce."));
        check(FollowUpEngine.hasMore(refs,"Łódź",prior),"extra information exists");
        AssistantInfo.Reply r=FollowUpEngine.more(refs,"Łódź","",prior,false);
        check(r!=null&&!r.text.contains("jest miastem w środkowej Polsce")&&r.sources.size()==1,"new information not old");
        prior.add(r.text);
        AssistantInfo.Reply next=FollowUpEngine.more(refs,"Łódź","",prior,false);
        check(next!=null&&!r.text.contains(next.text),"second follow-up different");
        prior.add(next.text);
        check(!FollowUpEngine.hasMore(refs,"Łódź",prior),"no false offer after exhaustion");
        check(FollowUpEngine.more(refs,"Łódź","muzea",Collections.emptyList(),false).text.contains("muzeów"),"topic focusing");
        check(FollowUpEngine.more(refs,"Łódź","piłka nożna",Collections.emptyList(),false)==null,"no fabricated detail");
        System.out.println("Assistant19Test: "+checks+" checks OK");
    }
}
