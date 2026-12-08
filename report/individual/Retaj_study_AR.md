# ورقة مذاكرة: رتاج الصخري (EvidenceLockerV1)

الملف: `scenario-a-evidence-locker/EvidenceLockerV1.java`

## الفكرة باختصار
عندنا 3 أدلة مشتركة (Weapon، DNA Sample، Fingerprint Card)، و6 محققين. كل محقق thread مستقل. كل محقق يسوي 5 جولات، وكل جولة فيها: يطلع الدليل، يستخدمه 5 ms، يتأكد إن السجل للحين باسمه، ويرجعه. ما في أي synchronization، فيصير race condition.

## شرح الكود دالة دالة

### `tryCheckOut(investigator)` (سطر 62)
```java
if (!checkedOut) {                 // CHECK: هل الدليل متاح؟
    pause(windowMs);               // نوسّع الفجوة بين الفحص والتنفيذ
    currentHolder = investigator;  // ACT: نكتب اسمها كحاملة الدليل
    checkedOut = true;             // نعلّم إنه مأخوذ
    addLog("OUT " + investigator); // نكتب سطر OUT في سجل الحيازة
    return true;
}
return false;                      // مأخوذ: انرفضت
```
- **المشكلة:** الفحص `if (!checkedOut)` والتنفيذ `checkedOut = true` خطوتين منفصلتين. محققتين ممكن يشوفون `false` مع بعض، فالثنتين ياخذون الدليل.
- **الكتابة فوق بعض:** الثانية تكتب اسمها فوق اسم الأولى في `currentHolder`.

### `addLog(entry)` (سطر 89)
```java
custodyLog[logCount] = entry;   // نكتب في الخانة رقم logCount
logCount++;                     // نزيد العداد
```
- **ليش يضيع سطر:** هذي خطوتين، و`logCount++` نفسها ثلاث خطوات: تقرأ، تجمع، تكتب.
- **كيف يصير:** لو two threads قروا نفس `logCount`، يكتبون في نفس الخانة، فالثاني يمسح سطر الأول، ويبقى في السجل خانة `null`. هذا هو الـ "lost custody entry".

### `returnItem(investigator)` (سطر 77)
- ترجع `checkedOut = false` و`currentHolder = null`، وتكتب سطر `IN`.
- **المشكلة:** لو محققتين معهم نفس الدليل، الأولى لما ترجعه تخليه "متاح" والثانية للحين ماسكته. عشان كذا يطلع في الـ output "record says nobody has it".

### `getHolder()` (سطر 84)
- ترجع `currentHolder`، أي مين السجل يقول ماسك الدليل.
- نستخدمها في الكشف. ما فيها حماية، فممكن تقرأ قيمة thread ثاني يغيرها بنفس اللحظة.

### `Investigator.run()` (سطر 119)
- لكل جولة تختار الدليل `(number + round) % 3`، فكل جولة محققتين يبون نفس الدليل.
- `while (!item.tryCheckOut(...))`: لو انرفضت تعد `refused++`، وتنتظر 2 ms، وتعيد المحاولة.
- بعد ما تاخذه تنتظر `USE_MS` (الاستخدام)، وبعدها تسوي **الكشف**: لو `getHolder()` مو اسمها تعد `conflicts++` وتطبع `CONFLICT: ...`.
- بعدين ترجع الدليل.
- العدادات (`checkouts`, `refused`, `conflicts`, `logWrites`) خاصة بكل thread، ما أحد غيره يكتب فيها.

### `main()` (سطر 159)
- تقرأ الـ arguments: عدد المحققين، الـ sleep، عدد الجولات.
- تسوي الأدلة الثلاثة.
- `start()` لكل الـ threads في loop، وبعدها `join()` للكل في loop ثاني، عشان يشتغلون فعلاً بنفس الوقت.
- بعد `join()` تجمع عدادات كل thread.
- لكل دليل تقارن: المتوقع (مجموع `logWrites`) مقابل الموجود (الخانات اللي مو `null`)، والفرق هو `lost`.
- تطبع الـ SUMMARY.

## يعني ويش race condition في برنامجي؟
النتيجة تعتمد على توقيت الـ threads. في الـ run حقي طلع 18 conflict: مثلاً Inv-1 وInv-4 أخذوا Fingerprint Card بنفس الوقت. وسجل الـ Weapon صار `OUT Inv-5 | OUT Inv-2 | IN Inv-2 | IN Inv-5`، يعني شخصين ماسكين السلاح مع بعض.

## ليش الـ sleep ما "يسوي" الـ bug؟
- **الفجوة موجودة أصلاً:** بين الفحص والتنفيذ فيه فجوة حتى بدون sleep، بس قصيرة (nanoseconds)، فالمشكلة نادراً تطلع.
- **الـ sleep يوسّعها بس:** الـ 2 ms توسع الفجوة الموجودة عشان نقدر نقيسها.
- **الدليل من الـ runs:** في الـ runs بدون sleep (`A-V1-nosleep`) طلع 0 conflict، بس run 2 ضيّع custody entry. يعني الـ bug موجود حتى بدون sleep.
- **ونسخة V2:** فيها نفس الـ sleep بالضبط، بس داخل الـ lock، وطلع فيها 0 conflict. فالمشكلة من غياب الـ lock، مو من الـ sleep.

## الأسئلة المتوقعة من د. عهود

1. **ويش الـ race condition في برنامجك؟**
   محققتين يسوون `tryCheckOut` على نفس الدليل بنفس الوقت، والثنتين يشوفون `checkedOut == false` قبل لا أحد يغيرها، فالثنتين ياخذونه.
2. **ليش حطيتي `Thread.sleep`؟ مو غش؟**
   لا. الفجوة موجودة أصلاً بس قصيرة. الـ sleep يوسعها عشان نشوفها. وV2 فيها نفس الـ sleep وطلع 0 conflict.
3. **كيف يضيع سطر من السجل؟**
   `custodyLog[logCount] = entry; logCount++;` خطوتين. لو two threads قروا نفس `logCount`، يكتبون في نفس الخانة ويمسح واحد الثاني.
4. **كيف تكتشفين الـ conflict؟**
   بعد الاستخدام المحققة تقرأ `getHolder()`. لو مو اسمها، أو `null`، معناها أحد ثاني أخذ الدليل أو رجّعه وهو معها.
5. **ليش ما استخدمتي عداد مشترك؟**
   لأن `count++` من كذا thread نفسه race وبيعطي أرقام غلط. كل thread يعد في متغيراته، و`main` يجمعها بعد `join()`.
6. **ليش `start()` للكل أول وبعدين `join()`؟**
   لو سويت start وjoin واحد واحد، بيشتغل thread واحد بس كل مرة وما بيصير race.
7. **ويش يسوي `join()`؟**
   `main` ينتظر لين الـ thread يخلص. نحتاجه قبل لا نقرأ العدادات والسجلات.
8. **ليش الـ chain of custody مهم؟**
   المحكمة تبي دليل إن شخص واحد بس ماسك الدليل بأي وقت. سجل مثل `OUT Inv-5, OUT Inv-2` يعني شخصين، فالدليل ممكن ينرفض.
9. **في runs طلع 0 conflict. يعني V1 صح؟**
   لا. الـ race في الكود نفسه. ظهوره يعتمد على الـ scheduling وعدد الـ cores وحجم الفجوة. حتى بدون sleep ضاع سطر في run 2.
10. **من أي لاب أخذتي الـ threads؟**
    LAB8 (`extends Thread`)، وLAB15/LAB16 (اسم الـ thread و`getName()`)، وLAB11 (`join()`).
