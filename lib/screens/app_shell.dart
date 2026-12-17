import 'dart:convert';
import 'package:flutter/material.dart';
import 'package:http/http.dart' as http;
import 'package:shared_preferences/shared_preferences.dart';
import '../app.dart';

const surahs = <String>['الفاتحة','البقرة','آل عمران','النساء','المائدة','الأنعام','الأعراف','الأنفال','التوبة','يونس','هود','يوسف','الرعد','إبراهيم','الحجر','النحل','الإسراء','الكهف','مريم','طه','الأنبياء','الحج','المؤمنون','النور','الفرقان','الشعراء','النمل','القصص','العنكبوت','الروم','لقمان','السجدة','الأحزاب','سبأ','فاطر','يس','الصافات','ص','الزمر','غافر','فصلت','الشورى','الزخرف','الدخان','الجاثية','الأحقاف','محمد','الفتح','الحجرات','ق','الذاريات','الطور','النجم','القمر','الرحمن','الواقعة','الحديد','المجادلة','الحشر','الممتحنة','الصف','الجمعة','المنافقون','التغابن','الطلاق','التحريم','الملك','القلم','الحاقة','المعارج','نوح','الجن','المزمل','المدثر','القيامة','الإنسان','المرسلات','النبأ','النازعات','عبس','التكوير','الانفطار','المطففين','الانشقاق','البروج','الطارق','الأعلى','الغاشية','الفجر','البلد','الشمس','الليل','الضحى','الشرح','التين','العلق','القدر','البينة','الزلزلة','العاديات','القارعة','التكاثر','العصر','الهمزة','الفيل','قريش','الماعون','الكوثر','الكافرون','النصر','المسد','الإخلاص','الفلق','الناس'];
String tr(String l,String fa,String en,String ar)=>l=='en'?en:l=='ar'?ar:fa;
Future<Map<String,dynamic>> api(String url) async { final r=await http.get(Uri.parse(url),headers:{'User-Agent':'ZadAlMaad/0.2.20'}).timeout(const Duration(seconds:25)); if(r.statusCode!=200) throw Exception('HTTP '+r.statusCode.toString()); return jsonDecode(utf8.decode(r.bodyBytes)) as Map<String,dynamic>; }

class AppShell extends StatefulWidget { const AppShell({super.key}); @override State<AppShell> createState()=>_AppShellState(); }
class _AppShellState extends State<AppShell>{
 String lang='fa'; int tab=0; bool ready=false;
 @override void initState(){super.initState();SharedPreferences.getInstance().then((p){if(mounted)setState((){lang=p.getString('language')??'fa';ready=true;});});}
 Future<void> chooseLanguage() async {final v=await showDialog<String>(context:context,builder:(c)=>SimpleDialog(title:const Text('انتخاب زبان'),children:[SimpleDialogOption(onPressed:()=>Navigator.pop(c,'fa'),child:const Text('🇮🇷 فارسی')),SimpleDialogOption(onPressed:()=>Navigator.pop(c,'ar'),child:const Text('🇸🇦 العربية')),SimpleDialogOption(onPressed:()=>Navigator.pop(c,'en'),child:const Text('🇬🇧 English'))]));if(v!=null){final p=await SharedPreferences.getInstance();await p.setString('language',v);setState(()=>lang=v);}}
 void open(Widget page)=>Navigator.push(context,MaterialPageRoute(builder:(_)=>Directionality(textDirection:lang=='en'?TextDirection.ltr:TextDirection.rtl,child:page)));
 @override Widget build(BuildContext context){if(!ready)return const Scaffold(body:Center(child:CircularProgressIndicator()));return Directionality(textDirection:lang=='en'?TextDirection.ltr:TextDirection.rtl,child:Scaffold(body:SafeArea(bottom:false,child:IndexedStack(index:tab,children:[HomeView(lang:lang,open:open,settings:chooseLanguage,selectTab:(v)=>setState(()=>tab=v)),CalendarScreen(lang:lang),AboutScreen(lang:lang),ProfileScreen(lang:lang,settings:chooseLanguage)])),bottomNavigationBar:BottomNavigationBar(currentIndex:tab,type:BottomNavigationBarType.fixed,onTap:(v)=>setState(()=>tab=v),selectedItemColor:ZadAlMaadApp.blue,items:[BottomNavigationBarItem(icon:const Icon(Icons.home),label:tr(lang,'خانه','Home','الرئيسية')),BottomNavigationBarItem(icon:const Icon(Icons.calendar_month),label:tr(lang,'تقویم','Calendar','التقويم')),BottomNavigationBarItem(icon:const Icon(Icons.info_outline),label:tr(lang,'درباره','About','حول')),BottomNavigationBarItem(icon:const Icon(Icons.person_outline),label:tr(lang,'کاربری','Profile','الحساب'))]))); }
}

class HomeView extends StatefulWidget {const HomeView({super.key,required this.lang,required this.open,required this.settings,required this.selectTab});final String lang;final ValueChanged<Widget> open;final VoidCallback settings;final ValueChanged<int> selectTab;@override State<HomeView> createState()=>_HomeViewState();}
class _HomeViewState extends State<HomeView>{
 String verse='در حال دریافت آیه امروز...',translation='',ref='';
 @override void initState(){super.initState();loadVerse();}
 Future<void> loadVerse()async{const coordinates=<List<int>>[[93,5],[94,5],[94,6],[87,14],[87,15],[89,27],[89,28],[89,29],[89,30],[2,152],[13,28],[14,7],[16,97],[20,46],[29,69],[39,53],[40,60],[2,286],[3,139],[65,3],[8,46],[15,56],[39,10],[50,16],[55,13],[55,60],[93,3],[93,4],[94,7],[94,8]];final pair=coordinates[(DateTime.now().dayOfYear-1)%coordinates.length];final s=pair[0],a=pair[1];final k=widget.lang=='en'?'english_rwwad':'persian_ih';try{final j=await api('https://quranenc.com/api/v1/translation/aya/'+k+'/'+s.toString()+'/'+a.toString()+'?without_footnotes_symbols=1');final v=j['result'] as Map<String,dynamic>;if(mounted)setState((){verse=(v['arabic_text']??'').toString();translation=(v['translation']??'').toString();ref=(v['sura']??s).toString()+':'+(v['aya']??a).toString();});}catch(_){if(mounted)setState(()=>verse='أَلَا بِذِكْرِ اللَّهِ تَطْمَئِنُّ الْقُلُوبُ');}}
 Widget chip(String icon,String title,VoidCallback action)=>Padding(padding:const EdgeInsetsDirectional.only(end:8),child:ActionChip(avatar:Text(icon),label:Text(title),onPressed:action));
 @override Widget build(BuildContext context)=>ListView(padding:const EdgeInsets.fromLTRB(16,0,16,14),children:[
 Container(height:173,decoration:const BoxDecoration(borderRadius:BorderRadius.vertical(bottom:Radius.circular(72)),gradient:LinearGradient(colors:[Color(0xff051c70),Color(0xff0841be),Color(0xff1068dd)])),child:Stack(children:[Align(alignment:Alignment.center,child:Column(mainAxisSize:MainAxisSize.min,children:[const Text('زادالمعاد',style:TextStyle(fontFamily:'Lalezar',fontSize:30,color:Colors.white)),Text(tr(widget.lang,'همراه معنوی زندگی','Your spiritual companion','رفيقك الروحي'),style:const TextStyle(color:Colors.white))])),Positioned(right:4,top:8,child:IconButton(onPressed:widget.settings,icon:const Icon(Icons.language,color:Colors.white))),Positioned(left:4,top:8,child:IconButton(onPressed:()=>widget.open(SearchScreen(lang:widget.lang)),icon:const Icon(Icons.search,color:Colors.white))),Positioned(left:4,bottom:8,child:IconButton(onPressed:widget.settings,icon:const Icon(Icons.widget.settings,color:Colors.white)))])),
 const SizedBox(height:12),SizedBox(height:54,child:ListView(scrollDirection:Axis.horizontal,children:[chip('📖',tr(widget.lang,'قرآن کریم','Holy Quran','القرآن الكريم'),()=>widget.open(QuranScreen(lang:widget.lang))),chip('🙏',tr(widget.lang,'ادعیه','Prayers','الأدعية'),()=>widget.open(QuickAccessScreen(lang:widget.lang))),chip('📿',tr(widget.lang,'اذکار','Dhikr','الأذكار'),()=>widget.open(DhikrScreen(lang:widget.lang))),chip('▦',tr(widget.lang,'مناسبت‌ها','Occasions','المناسبات'),()=>widget.selectTab(1)),chip('🕌',tr(widget.lang,'عبادات','Worship','العبادات'),()=>widget.open(QuickAccessScreen(lang:widget.lang)))])),
 Container(height:220,padding:const EdgeInsets.all(16),decoration:BoxDecoration(gradient:const LinearGradient(colors:[Color(0xff041434),Color(0xff051c43),Color(0xff031331)]),borderRadius:BorderRadius.circular(26),border:Border.all(color:const Color(0xff4a6aa5))),child:Column(mainAxisAlignment:MainAxisAlignment.center,children:[Text('📖  '+tr(widget.lang,'آیه امروز','Verse of the day','آية اليوم'),style:const TextStyle(color:Color(0xffffca5b),fontSize:18)),const SizedBox(height:14),Text(verse,textAlign:TextAlign.center,maxLines:2,style:const TextStyle(fontFamily:'Amiri',fontSize:24,color:Colors.white)),if(translation.isNotEmpty)Text(translation,textAlign:TextAlign.center,maxLines:2,style:const TextStyle(color:Colors.white70,fontSize:12)),Text(ref,style:const TextStyle(color:Colors.white54,fontSize:11))])),
 const SizedBox(height:18),InkWell(onTap:()=>widget.open(AssistantScreen(lang:widget.lang)),child:Container(height:205,padding:const EdgeInsets.all(16),decoration:BoxDecoration(borderRadius:BorderRadius.circular(25),gradient:const LinearGradient(colors:[Color(0xffe2f4ff),Color(0xfff0f9ff),Color(0xffd5edff)])),child:Row(children:[Expanded(child:Column(mainAxisAlignment:MainAxisAlignment.center,crossAxisAlignment:CrossAxisAlignment.start,children:[Text(tr(widget.lang,'دستیار هوشمند زادالمعاد','Zad Al-Maad Smart Assistant','مساعد زاد المعاد الذكي'),style:const TextStyle(fontSize:18,fontWeight:FontWeight.bold,color:ZadAlMaadApp.navy)),const SizedBox(height:8),Text(tr(widget.lang,'برای ورود به فضای گفت‌وگو لمس کنید','Tap to enter the chat','اضغط للدخول إلى المحادثة')),const SizedBox(height:14),const CircleAvatar(backgroundColor:ZadAlMaadApp.blue,child:Icon(Icons.arrow_forward,color:Colors.white))])),const Expanded(child:Center(child:Text('🤖',style:TextStyle(fontSize:76))))]))),
 Card(child:ListTile(leading:const Icon(Icons.calendar_month),title:Text(tr(widget.lang,'تقویم و مناسبت‌ها','Calendar & occasions','التقويم والمناسبات')),onTap:()=>widget.selectTab(1))),Card(child:ListTile(leading:const Icon(Icons.info_outline),title:Text(tr(widget.lang,'درباره ما','About us','من نحن')),onTap:()=>widget.selectTab(2))),
 ]);}
}
extension DayOfYear on DateTime {int get dayOfYear=>difference(DateTime(year,1,1)).inDays+1;}

class SearchScreen extends StatefulWidget{const SearchScreen({super.key,required this.lang});final String lang;@override State<SearchScreen> createState()=>_SearchScreenState();}
class _SearchScreenState extends State<SearchScreen>{final c=TextEditingController();bool busy=false;List<Map<String,dynamic>> rows=[];List<String> history=[];@override void initState(){super.initState();SharedPreferences.getInstance().then((p){if(mounted)setState(()=>history=p.getStringList('quran_search_history')??[]);});}
 Future<void> search([String? term])async{final q=(term??c.text).trim();if(q.isEmpty)return;setState(()=>busy=true);try{final k=langKey(widget.lang);final j=await api('https://quranenc.com/api/v1/search/'+k+'/'+Uri.encodeComponent(q));rows=(j['result'] as List? ??[]).whereType<Map>().map((e)=>Map<String,dynamic>.from(e)).toList();final p=await SharedPreferences.getInstance();history.remove(q);history.insert(0,q);if(history.length>8)history=history.take(8).toList();await p.setStringList('quran_search_history',history);}catch(_){if(mounted)ScaffoldMessenger.of(context).showSnackBar(const SnackBar(content:Text('جست‌وجو انجام نشد؛ اتصال اینترنت را بررسی کنید.')));}finally{if(mounted)setState(()=>busy=false);}}
 @override Widget build(BuildContext context)=>Scaffold(appBar:AppBar(title:Text(tr(widget.lang,'جست‌وجو در قرآن','Search Quran','البحث في القرآن'))),body:ListView(padding:const EdgeInsets.all(16),children:[TextField(controller:c,onSubmitted:(_)=>search(),decoration:InputDecoration(hintText:tr(widget.lang,'واژه یا عبارت...','Word or phrase...','كلمة أو عبارة...'),suffixIcon:IconButton(onPressed:busy?null:()=>search(),icon:const Icon(Icons.search)),border:const OutlineInputBorder())),if(busy)const LinearProgressIndicator(),Wrap(children:history.map((s)=>ActionChip(label:Text(s),onPressed:()=>search(s))).toList()),...rows.map((r)=>Card(child:ListTile(title:Text((r['sura']??'').toString()+' • '+(r['aya']??'').toString()),subtitle:Text((r['arabic_text']??'').toString()+'\n'+(r['translation']??'').toString(),style:const TextStyle(fontFamily:'Sahel')))))]));}
String langKey(String l)=>l=='en'?'english_rwwad':'persian_ih';

class QuranScreen extends StatefulWidget{const QuranScreen({super.key,required this.lang});final String lang;@override State<QuranScreen> createState()=>_QuranScreenState();}
class _QuranScreenState extends State<QuranScreen>{int surah=1,ayah=0;bool busy=true;List<Map<String,dynamic>> verses=[];@override void initState(){super.initState();load();}
 Future<void> load()async{setState(()=>busy=true);try{final j=await api('https://quranenc.com/api/v1/translation/sura/'+langKey(widget.lang)+'/'+surah.toString());verses=(j['result'] as List? ??[]).whereType<Map>().map((e)=>Map<String,dynamic>.from(e)).toList();ayah=ayah.clamp(0,verses.isEmpty?0:verses.length-1);}catch(_){if(mounted)ScaffoldMessenger.of(context).showSnackBar(const SnackBar(content:Text('بارگذاری سوره ناموفق بود.')));}finally{if(mounted)setState(()=>busy=false);}}
 @override Widget build(BuildContext context){final v=verses.isEmpty?<String,dynamic>{}:verses[ayah];return Scaffold(appBar:AppBar(title:Text(tr(widget.lang,'قرآن کریم','The Holy Quran','القرآن الكريم'))),body:Column(children:[Padding(padding:const EdgeInsets.all(12),child:DropdownButtonFormField<int>(value:surah,isExpanded:true,items:List.generate(114,(i)=>DropdownMenuItem(value:i+1,child:Text((i+1).toString()+'. '+surahs[i]))),onChanged:(n){if(n!=null){setState(()=>surah=n);ayah=0;load();}})),if(busy)const Expanded(child:Center(child:CircularProgressIndicator()))else Expanded(child:ListView(padding:const EdgeInsets.all(16),children:[Text(surahs[surah-1]+' • '+tr(widget.lang,'آیه','Ayah','آية')+' '+(ayah+1).toString(),textAlign:TextAlign.center),Card(child:Padding(padding:const EdgeInsets.all(18),child:Column(children:[Text((v['arabic_text']??'').toString(),textAlign:TextAlign.center,style:const TextStyle(fontFamily:'Amiri',fontSize:28,height:2,color:ZadAlMaadApp.navy)),const Divider(),Text((v['translation']??'').toString(),textAlign:TextAlign.center,style:const TextStyle(height:1.8))]))),Row(children:[Expanded(child:OutlinedButton(onPressed:ayah>0?()=>setState(()=>ayah--):null,child:Text(tr(widget.lang,'آیه قبل','Previous','السابق')))),const SizedBox(width:8),Expanded(child:ElevatedButton(onPressed:ayah+1<verses.length?()=>setState(()=>ayah++):null,child:Text(tr(widget.lang,'آیه بعد','Next','التالي'))))]),TextButton(onPressed:surah<114?(){setState(()=>surah++);ayah=0;load();}:null,child:Text(tr(widget.lang,'سوره بعدی','Next surah','السورة التالية'))),const Text('Translation source: QuranEnc.com',textAlign:TextAlign.center,style:TextStyle(fontSize:10,color:ZadAlMaadApp.muted))]))]));}}
class DhikrScreen extends StatefulWidget{const DhikrScreen({super.key,required this.lang});final String lang;@override State<DhikrScreen> createState()=>_DhikrScreenState();}
class _DhikrScreenState extends State<DhikrScreen>{final defaults=['صلوات','سُبْحَانَ اللَّهِ','الْحَمْدُ لِلَّهِ','اللَّهُ أَكْبَرُ','لَا إِلَٰهَ إِلَّا اللَّهُ','أَسْتَغْفِرُ اللَّهَ'];List<String> custom=[];int selected=0,count=0;List<String> get items=>[...defaults,...custom];@override void initState(){super.initState();SharedPreferences.getInstance().then((p){if(mounted)setState(()=>custom=p.getStringList('custom_dhikr')??[]);});}
 Future<void> add()async{final c=TextEditingController();final s=await showDialog<String>(context:context,builder:(x)=>AlertDialog(title:const Text('افزودن ذکر دلخواه'),content:TextField(controller:c),actions:[TextButton(onPressed:()=>Navigator.pop(x),child:const Text('انصراف')),TextButton(onPressed:()=>Navigator.pop(x,c.text.trim()),child:const Text('ذخیره'))]));if(s!=null&&s.isNotEmpty){custom.add(s);final p=await SharedPreferences.getInstance();await p.setStringList('custom_dhikr',custom);setState(()=>selected=items.length-1);}}
 @override Widget build(BuildContext context)=>Scaffold(appBar:AppBar(title:Text(tr(widget.lang,'ذکرشمار','Dhikr counter','عداد الأذكار'))),body:Padding(padding:const EdgeInsets.all(18),child:Column(children:[DropdownButton<int>(isExpanded:true,value:selected,items:List.generate(items.length,(i)=>DropdownMenuItem(value:i,child:Text(items[i]))),onChanged:(v)=>setState(()=>selected=v??0)),const Spacer(),Text(items[selected],style:const TextStyle(fontFamily:'Amiri',fontSize:25,color:ZadAlMaadApp.navy)),const SizedBox(height:18),GestureDetector(onTap:()=>setState(()=>count++),child:Container(width:220,height:220,decoration:const BoxDecoration(shape:BoxShape.circle,gradient:LinearGradient(colors:[Color(0xff073070),Color(0xff1875f4)])),child:Center(child:Text(count.toString(),style:const TextStyle(fontSize:64,color:Colors.white))))),const SizedBox(height:12),Text(tr(widget.lang,'برای شمارش روی دایره لمس کنید','Tap the circle to count','المس الدائرة للعد')),const Spacer(),Row(children:[Expanded(child:OutlinedButton(onPressed:()=>setState(()=>count=0),child:Text(tr(widget.lang,'صفر کردن','Reset','إعادة ضبط')))),const SizedBox(width:8),Expanded(child:ElevatedButton(onPressed:add,child:Text(tr(widget.lang,'افزودن ذکر','Add dhikr','إضافة ذكر'))))]),if(custom.isNotEmpty)TextButton(onPressed:()async{custom.remove(items[selected]);final p=await SharedPreferences.getInstance();await p.setStringList('custom_dhikr',custom);setState(()=>selected=0);},child:Text(tr(widget.lang,'حذف ذکر دلخواه','Delete custom dhikr','حذف الذكر'))),const Spacer()])));}

class CalendarScreen extends StatefulWidget {
  const CalendarScreen({super.key, required this.lang});
  final String lang;
  @override
  State<CalendarScreen> createState() => _CalendarScreenState();
}
class _CalendarScreenState extends State<CalendarScreen> {
  DateTime month = DateTime(DateTime.now().year, DateTime.now().month);
  DateTime selected = DateTime.now();
  Map<String, String> reminders = {};
  String key(DateTime d) => d.year.toString() + '-' + d.month.toString().padLeft(2, '0') + '-' + d.day.toString().padLeft(2, '0');
  @override
  void initState() { super.initState(); restore(); }
  Future<void> restore() async {
    final p = await SharedPreferences.getInstance();
    try { reminders = Map<String, String>.from(jsonDecode(p.getString('calendar_reminders') ?? '{}')); } catch (_) {}
    if (mounted) setState(() {});
  }
  Future<void> edit() async {
    final c = TextEditingController(text: reminders[key(selected)] ?? '');
    final value = await showDialog<String>(context: context, builder: (x) => AlertDialog(
      title: const Text('یادآوری روزانه شما'),
      content: TextField(controller: c, minLines: 3, maxLines: 5, decoration: const InputDecoration(hintText: 'برای این روز یادداشتی بنویسید...')),
      actions: [
        TextButton(onPressed: () => Navigator.pop(x), child: const Text('انصراف')),
        TextButton(onPressed: () => Navigator.pop(x, c.text.trim()), child: const Text('ذخیره')),
      ],
    ));
    if (value != null) {
      if (value.isEmpty) { reminders.remove(key(selected)); } else { reminders[key(selected)] = value; }
      final p = await SharedPreferences.getInstance();
      await p.setString('calendar_reminders', jsonEncode(reminders));
      if (mounted) setState(() {});
    }
  }
  @override
  Widget build(BuildContext context) {
    final first = DateTime(month.year, month.month, 1);
    final days = DateTime(month.year, month.month + 1, 0).day;
    final offset = (first.weekday + 1) % 7;
    final weekCount = ((offset + days + 6) ~/ 7);
    final calendarRows = <Widget>[];
    for (var week = 0; week < weekCount; week++) {
      final cells = <Widget>[];
      for (var col = 0; col < 7; col++) {
        final number = week * 7 + col - offset + 1;
        if (number < 1 || number > days) {
          cells.add(const Expanded(child: SizedBox(height: 48)));
        } else {
          final date = DateTime(month.year, month.month, number);
          final active = key(date) == key(selected);
          cells.add(Expanded(child: Padding(
            padding: const EdgeInsets.all(2),
            child: InkWell(
              onTap: () => setState(() => selected = date),
              child: Container(
                height: 48,
                decoration: BoxDecoration(
                  color: active ? const Color(0xffdeefff) : Colors.white,
                  borderRadius: BorderRadius.circular(10),
                  border: Border.all(color: active ? ZadAlMaadApp.blue : const Color(0xffe8edf3)),
                ),
                child: Column(mainAxisAlignment: MainAxisAlignment.center, children: [
                  Text(number.toString(), style: TextStyle(fontWeight: active ? FontWeight.bold : FontWeight.normal)),
                  if (reminders.containsKey(key(date))) const Icon(Icons.circle, size: 5, color: ZadAlMaadApp.gold),
                ]),
              ),
            ),
          )));
        }
      }
      calendarRows.add(Row(children: cells));
    }
    return Scaffold(
      appBar: AppBar(title: Text(tr(widget.lang, 'تقویم و مناسبت‌ها', 'Calendar & occasions', 'التقويم والمناسبات'))),
      body: ListView(padding: const EdgeInsets.all(14), children: [
        Card(child: Padding(padding: const EdgeInsets.all(12), child: Column(children: [
          Row(children: [
            IconButton(onPressed: () => setState(() => month = DateTime(month.year, month.month - 1)), icon: const Icon(Icons.chevron_right)),
            Expanded(child: Text(month.year.toString() + '/' + month.month.toString().padLeft(2, '0'), textAlign: TextAlign.center, style: const TextStyle(fontWeight: FontWeight.bold, fontSize: 18))),
            IconButton(onPressed: () => setState(() => month = DateTime(month.year, month.month + 1)), icon: const Icon(Icons.chevron_left)),
          ]),
          Row(children: ['ش','ی','د','س','چ','پ','ج'].map((v) => Expanded(child: Text(v, textAlign: TextAlign.center))).toList()),
          ...calendarRows,
        ]))),
        Card(child: ListTile(
          title: Text(key(selected)),
          subtitle: Text(reminders[key(selected)] ?? tr(widget.lang, 'یادآوری ثبت نشده است.', 'No reminder saved.', 'لا يوجد تذكير.')),
          trailing: IconButton(onPressed: edit, icon: const Icon(Icons.edit_calendar)),
        )),
        Padding(padding: const EdgeInsets.all(8), child: Text(
          tr(widget.lang,
            'توجه: نسخه Kotlin از تقویم هجری شمسی و قمری و مناسبت‌ها استفاده می‌کند. تبدیل دقیق تقویم و فهرست مناسبت‌ها هنوز در Flutter تکمیل نشده است؛ این صفحه فعلاً تقویم میلادی دستگاه و یادآوری محلی را ارائه می‌کند.',
            'Note: The Kotlin version uses Solar Hijri/lunar dates and religious occasions. Exact calendar conversion and occasion data are not yet ported; this screen currently provides the device Gregorian calendar and local reminders.',
            'تنبيه: نسخة Kotlin تستخدم التقويمين الشمسي والهجري والمناسبات. لم يكتمل نقل التحويل الدقيق والمناسبات بعد؛ تعرض هذه الصفحة حالياً التقويم الميلادي وتذكيرات محلية.'),
          style: const TextStyle(fontSize: 11, color: ZadAlMaadApp.muted),
        )),
      ]),
    );
  }
}

class AssistantScreen extends StatelessWidget{const AssistantScreen({super.key,required this.lang});final String lang;@override Widget build(BuildContext context)=>Scaffold(appBar:AppBar(title:Text(tr(lang,'دستیار هوشمند زادالمعاد','Zad Al-Maad Smart Assistant','مساعد زاد المعاد الذكي'))),body:ListView(padding:const EdgeInsets.all(18),children:[Center(child:Image.asset('assets/images/app_icon.png',width:100,height:100,errorBuilder:(_,__,___)=>const Icon(Icons.smart_toy,size:90))),const SizedBox(height:14),Card(child:Padding(padding:const EdgeInsets.all(16),child:Column(children:[Text(tr(lang,'برای آرامش دل چه دعایی بخوانم؟','Which prayer can I read for peace of heart?','ما الدعاء الذي أقرؤه لطمأنينة القلب؟')),const SizedBox(height:12),const Text('﴿رَبِّ اشْرَحْ لِي صَدْرِي ۝ وَيَسِّرْ لِي أَمْرِي﴾',textAlign:TextAlign.center,style:TextStyle(fontFamily:'Amiri',fontSize:24,color:ZadAlMaadApp.navy)),const SizedBox(height:10),Text(tr(lang,'پروردگارا! سینه‌ام را گشاده دار و کارم را برایم آسان گردان.','My Lord, expand my breast and make my task easy for me.','رَبِّ اشْرَحْ لِي صَدْرِي وَيَسِّرْ لِي أَمْرِي.')),Text(tr(lang,'سوره طه، آیات ۲۵ و ۲۶ • نمونه پاسخ','Surah Taha, verses 25–26 • Sample answer','سورة طه، الآيتان ٢٥ و٢٦ • إجابة نموذجية'),style:const TextStyle(color:ZadAlMaadApp.blue,fontSize:11))]))),const SizedBox(height:12),Text(tr(lang,'پاسخ‌گویی خودکار در نسخه Kotlin نیز غیرفعال است و هنوز سرویس هوش مصنوعی به برنامه متصل نشده است.','Automated replies are disabled in the Kotlin version too; no AI service is connected yet.','الردود الآلية معطلة في نسخة Kotlin أيضاً؛ لم يتم ربط خدمة ذكاء اصطناعي بعد.'),style:const TextStyle(color:ZadAlMaadApp.muted)),...['تفسیر یک آیه','دعای آرامش','احکام نماز','معنای یک ذکر'].map((s)=>Card(child:ListTile(leading:const Icon(Icons.auto_awesome),title:Text(s))))]));}}
class QuickAccessScreen extends StatelessWidget {
  const QuickAccessScreen({super.key, required this.lang});
  final String lang;
  @override
  Widget build(BuildContext context) {
    const items = ['قرآن کریم','نماز قضا','روزه قضا','ذکر هفته','صلوات‌شمار','زیارت عاشورا','دعای توسل','دعای کمیل','دعای ندبه','مفاتیح الجنان'];
    return Scaffold(
      appBar: AppBar(title: Text(tr(lang, 'دسترسی سریع', 'Quick access', 'الوصول السريع'))),
      body: ListView(children: [
        for (final item in items)
          Card(child: ListTile(
            leading: const Icon(Icons.menu_book, color: ZadAlMaadApp.blue),
            title: Text(item),
            trailing: const Icon(Icons.chevron_left),
            onTap: () => ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text('محتوای کامل بخش «' + item + '» هنوز منتقل نشده است.'))),
          )),
      ]),
    );
  }
}
class AboutScreen extends StatelessWidget {
  const AboutScreen({super.key, required this.lang});
  final String lang;
  @override
  Widget build(BuildContext context) {
    const story = [
      'زادالمعاد با یک ایده ساده شکل گرفت: فراهم کردن همراهی معنوی و دسترسی آسان به محتوای ارزشمند دینی در زندگی روزمره.',
      'هدف این بود که قرآن، دعاها، اذکار، مناسبت‌ها و راهنمای عبادات در محیطی منظم و خوش‌ساخت کنار یکدیگر قرار بگیرند.',
      'این برنامه برای کوتاه‌تر کردن فاصله میان علاقه‌مندان به معارف اسلامی و منابع کاربردی و قابل استفاده طراحی شد.',
      'سادگی در دسترسی، خوانایی متن‌ها و آرامش بصری از اصول مهم طراحی زادالمعاد بوده‌اند.',
      'در مسیر ساخت، تلاش شد تجربه‌ای فراهم شود که هم برای استفاده روزانه مناسب باشد و هم مسیر رشد و یادگیری را آسان کند.',
      'تقویم شمسی و قمری، آیه روز و ابزارهای یادآوری، برای پیوند دادن زمان روزمره با لحظه‌های معنوی در نظر گرفته شده‌اند.',
      'پشت این تجربه، ماه‌ها تلاش شبانه‌روزی، آزمون، بازبینی و بهبود مستمر قرار دارد.',
      'این مسیر چندماهه با پیگیری و کوشش سپهر جهانبخش پیش رفته تا ایده اولیه به محصولی قابل استفاده تبدیل شود.',
      'زادالمعاد همچنان با نگاه به بازخورد کاربران و نیازهای واقعی آنان توسعه پیدا می‌کند.',
      'امید ما این است که این برنامه همراهی کوچک اما ماندگار برای لحظه‌های تلاوت، دعا، یاد خدا و آرامش شما باشد.',
    ];
    return Scaffold(
      appBar: AppBar(title: Text(tr(lang, 'درباره زادالمعاد', 'About Zad Al-Maad', 'عن زاد المعاد'))),
      body: ListView(padding: const EdgeInsets.all(16), children: [
        Center(child: Image.asset('assets/images/app_icon.png', width: 112, height: 112, errorBuilder: (_, __, ___) => const Icon(Icons.mosque, size: 90))),
        const Text('زادالمعاد', textAlign: TextAlign.center, style: TextStyle(fontFamily: 'Lalezar', fontSize: 28, color: ZadAlMaadApp.navy)),
        Text(tr(lang, 'همراه معنوی زندگی', 'Your spiritual companion', 'رفيقك الروحي'), textAlign: TextAlign.center),
        const SizedBox(height: 12),
        for (var i = 0; i < story.length; i++)
          Card(child: ListTile(
            leading: CircleAvatar(backgroundColor: const Color(0xffe7f6ff), child: Text((i + 1).toString(), style: const TextStyle(color: ZadAlMaadApp.navy))),
            title: Text(story[i]),
          )),
      ]),
    );
  }
}
class ProfileScreen extends StatelessWidget{const ProfileScreen({super.key,required this.lang,required this.settings});final String lang;final VoidCallback settings;@override Widget build(BuildContext context)=>Scaffold(appBar:AppBar(title:Text(tr(lang,'کاربری و تنظیمات','Profile & settings','الحساب والإعدادات'))),body:ListView(children:[ListTile(leading:const Icon(Icons.language),title:Text(tr(lang,'زبان برنامه','App language','لغة التطبيق')),onTap:settings),const ListTile(leading:Icon(Icons.info_outline),title:Text('ZadAlMaad • 0.2.20')),const ListTile(leading:Icon(Icons.person_outline),title:Text('طراحی و توسعه: سپهر جهانبخش'))]));}
