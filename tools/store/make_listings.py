"""
스토어 등록정보 원고를 docs/store/<언어>/설명문구.txt 로 만든다.  python tools/store/make_listings.py
Play 제한: 앱 이름 30자, 짧은 설명 80자, 자세한 설명 4000자 (스크립트가 길이를 검사함)
"""
import os, sys

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))

L = {
"ko": dict(
name="냉장고 알리미 - 소비기한 관리",
short="영수증 한 장이면 등록 끝! 소비기한 전에 알려주고, 알림에서 바로 '먹었어요'",
full="""냉장고 속 잊혀진 식재료, 이제 버리지 마세요.
영수증만 찍으면 품목·가격이 한 번에 등록되고, 기한이 다가오면 알려 드려요.

■ 회원가입 없이, 전부 무료
· 로그인·회원가입 없음. 모든 기록은 내 휴대폰에만 저장돼요.
· 영수증 인식, 바코드, 포장지 날짜 인식까지 추가 결제 없이 모두 무료예요.

■ 등록은 3초
· 영수증 찍기: 장 본 영수증을 찍으면 품목과 가격을 한 번에 읽어요.
· 바코드: 상품 바코드를 비추면 이름과 기한을 채워 드려요.
· 포장지 날짜: 소비기한 글자를 찍으면 정확한 날짜로 등록돼요.
· 직접 등록: 이름만 적어도 보관 위치와 기한을 추천하고, 한 번 고친 값은 기억해요.

■ 알림에서 바로 정리
· 기한 하루 전과 당일, 품목마다 알림이 와요.
· 알림의 '먹었어요 / 버렸어요 / 내일 다시' 버튼으로 앱을 열지 않고 정리해요.
· 실수로 눌러도 '되돌리기'로 바로 복구돼요.

■ 버리는 돈이 보여요
· 이번 달 먹은 것과 버린 것을 실제 금액으로 보여 주는 절약 리포트
· 임박한 재료로 만들 수 있는 레시피 검색

■ 그 밖에
· 개봉하면 기한을 '개봉 후 N일'로 자동 조정
· 장보기 목록, 같은 품목 수량 합치기
· 홈 화면 위젯, 어두운 테마, 큰 글씨 지원
· CSV 백업·복원

※ 추천 기한은 참고용이에요. 포장지에 적힌 날짜를 꼭 확인하세요.
※ 무료 제공을 위해 하단에 광고가 표시됩니다."""),

"en": dict(
name="Fridge Alert: Expiry Tracker",
short="Snap a receipt to add groceries. Get reminded before food expires. Free.",
full="""Stop throwing away forgotten food.
Snap your grocery receipt to add items and prices at once, and get reminded before anything expires.

■ Free, no sign-up
· No account, no login. Everything stays on your phone.
· Receipt scanning, barcodes and package date reading are all free — no subscription.

■ Add food in seconds
· Scan a receipt: reads items and prices from your grocery receipt at once.
· Barcode: point at a barcode to fill in the name and a suggested date.
· Package date: snap the "use by" or "best before" date for the exact day.
· Manual: just type a name and get a suggested storage place and date. Your edits are remembered.

■ Clear it right from the notification
· Get a reminder for each item the day before and on the day it expires.
· Tap "Eaten", "Thrown out" or "Remind tomorrow" without opening the app.
· Tapped by mistake? Undo it instantly.

■ See the money you waste
· A monthly report of what you ate and threw out, in real prices
· Recipe search using food that's about to expire

■ And more
· Opened something? The date adjusts to "N days after opening"
· Shopping list and merging duplicate items
· Home screen widget, dark theme and large text support
· CSV backup and restore

※ Suggested dates are estimates. Always check the date on the package.
※ Ads are shown at the bottom to keep the app free."""),

"es-419": dict(
name="Alerta Refri: Caducidad",
short="Escanea tu ticket del súper y te avisamos antes de que caduque. Gratis.",
full="""Deja de tirar comida olvidada en el refri.
Escanea el ticket del súper para agregar alimentos y precios de una vez, y te avisamos antes de que caduquen.

■ Gratis y sin registro
· Sin cuenta ni inicio de sesión. Todo se guarda en tu teléfono.
· Escanear tickets, códigos de barras y fechas del empaque es gratis, sin suscripción.

■ Agrega alimentos en segundos
· Escanear ticket: lee los alimentos y precios del ticket de una vez.
· Código de barras: apunta al código y llenamos el nombre y una fecha sugerida.
· Fecha del empaque: toma foto de la fecha de caducidad para registrar el día exacto.
· Manual: escribe solo el nombre y te sugerimos dónde guardarlo y la fecha. Recordamos tus cambios.

■ Registra desde la notificación
· Te avisamos de cada alimento un día antes y el día que vence.
· Toca "Comido", "Tirado" o "Recordar mañana" sin abrir la app.
· ¿Te equivocaste? Deshazlo al instante.

■ Mira cuánto dinero desperdicias
· Reporte mensual de lo que comiste y tiraste, con precios reales
· Búsqueda de recetas con alimentos por vencer

■ Y además
· ¿Lo abriste? La fecha se ajusta a "N días después de abrir"
· Lista del súper y suma de alimentos repetidos
· Widget en la pantalla de inicio, tema oscuro y letra grande
· Respaldo y restauración en CSV

※ La fecha sugerida es aproximada. Revisa siempre la fecha del empaque.
※ Se muestran anuncios en la parte inferior para que la app sea gratuita."""),

"pt-BR": dict(
name="Alerta Geladeira: Validade",
short="Escaneie o cupom do mercado e receba um aviso antes de vencer. Grátis.",
full="""Pare de jogar fora comida esquecida na geladeira.
Escaneie o cupom fiscal do mercado para adicionar itens e preços de uma vez, e receba um aviso antes de vencer.

■ Grátis e sem cadastro
· Sem conta e sem login. Tudo fica salvo no seu celular.
· Leitura de cupom, código de barras e validade da embalagem é tudo grátis, sem assinatura.

■ Adicione alimentos em segundos
· Escanear cupom: lê os itens e preços do cupom de uma vez.
· Código de barras: aponte para o código e preenchemos o nome e uma data sugerida.
· Validade da embalagem: fotografe a validade para registrar o dia exato.
· Manual: digite só o nome e sugerimos onde guardar e a data. Suas alterações ficam salvas.

■ Registre direto da notificação
· Você recebe um aviso de cada item um dia antes e no dia do vencimento.
· Toque em "Consumido", "Descartado" ou "Lembrar amanhã" sem abrir o app.
· Tocou sem querer? Desfaça na hora.

■ Veja quanto dinheiro vai para o lixo
· Relatório mensal do que você consumiu e descartou, com preços reais
· Busca de receitas com itens que vão vencer

■ E mais
· Abriu? A data muda para "N dias após abrir"
· Lista de compras e soma de itens repetidos
· Widget na tela inicial, tema escuro e letra grande
· Backup e restauração em CSV

※ A data sugerida é uma estimativa. Confira sempre a validade na embalagem.
※ Anúncios são exibidos na parte de baixo para manter o app gratuito."""),

"hi-IN": dict(
name="फ्रिज अलर्ट: एक्सपायरी ट्रैकर",
short="रसीद स्कैन करें, खाना खत्म होने से पहले याद दिलाएंगे। मुफ़्त, बिना लॉगिन।",
full="""फ्रिज में भूला हुआ खाना फेंकना बंद करें।
किराने की रसीद स्कैन करें और आइटम व कीमत एक साथ जुड़ जाएंगे, और खत्म होने से पहले आपको याद दिलाया जाएगा।

■ मुफ़्त, बिना साइन-अप
· कोई अकाउंट या लॉगिन नहीं। सब कुछ आपके फ़ोन में ही रहता है।
· रसीद स्कैन, बारकोड और पैकेट की तारीख पढ़ना — सब मुफ़्त, कोई सब्सक्रिप्शन नहीं।

■ सेकंडों में खाना जोड़ें
· रसीद स्कैन: रसीद से आइटम और कीमत एक साथ पढ़ता है।
· बारकोड: बारकोड दिखाएं, नाम और सुझाई गई तारीख भर जाएगी।
· पैकेट की तारीख: "Best before" या "Use by" की फ़ोटो लें और सही तारीख दर्ज करें।
· खुद लिखें: बस नाम लिखें, रखने की जगह और तारीख सुझाई जाएगी। आपके बदलाव याद रखे जाते हैं।

■ नोटिफ़िकेशन से ही हटाएं
· हर आइटम के लिए एक दिन पहले और उसी दिन रिमाइंडर आता है।
· ऐप खोले बिना "खा लिया", "फेंक दिया" या "कल याद दिलाएं" दबाएं।
· गलती से दबा दिया? तुरंत वापस लें।

■ देखें कितना पैसा बर्बाद हुआ
· हर महीने क्या खाया और क्या फेंका, असली कीमतों के साथ रिपोर्ट
· जल्द खत्म होने वाली चीज़ों से रेसिपी खोजें

■ और भी
· पैकेट खोला? तारीख "खोलने के बाद N दिन" हो जाती है
· खरीदारी सूची और एक जैसे आइटम जोड़ना
· होम स्क्रीन विजेट, डार्क थीम और बड़े अक्षर
· CSV बैकअप और रीस्टोर

※ सुझाई गई तारीख अनुमान है। हमेशा पैकेट पर लिखी तारीख देखें।
※ ऐप को मुफ़्त रखने के लिए नीचे विज्ञापन दिखाए जाते हैं।"""),
}

ok = True
for lang, d in L.items():
    for key, limit in (("name", 30), ("short", 80), ("full", 4000)):
        n = len(d[key])
        if n > limit:
            ok = False
            print(f"{lang} {key}: {n}자 > {limit}자", file=sys.stderr)
    out = os.path.join(ROOT, "docs", "store", lang)
    os.makedirs(out, exist_ok=True)
    with open(os.path.join(out, "설명문구.txt"), "w", encoding="utf-8-sig") as f:
        f.write(f"앱 이름 (30자 이내, {len(d['name'])}자)\n{d['name']}\n\n짧은 설명 (80자 이내, {len(d['short'])}자)\n{d['short']}\n\n자세한 설명 ({len(d['full'])}자)\n\n{d['full']}\n")
    print(lang, len(d["name"]), len(d["short"]), len(d["full"]))
sys.exit(0 if ok else 1)
