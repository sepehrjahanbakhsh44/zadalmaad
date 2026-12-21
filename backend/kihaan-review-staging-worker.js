import { handleKihaanReviewRequest } from "./kihaan-review-api.js";

const JSON_HEADERS = {
  "content-type": "application/json; charset=utf-8",
  "cache-control": "no-store",
  "x-content-type-options": "nosniff"
};

const REVIEW_CONSOLE = `<!doctype html>
<html lang="fa" dir="rtl">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>بازبینی پاسخ‌های کیهان</title>
<style>
:root{color-scheme:light dark;font-family:system-ui,sans-serif}
body{margin:0;background:Canvas;color:CanvasText}
main{max-width:900px;margin:auto;padding:24px 16px 60px}
h1{font-size:1.5rem;margin:0 0 8px}
.intro{line-height:1.9;opacity:.85;margin:0 0 22px}
.card{border:1px solid color-mix(in srgb,CanvasText 20%,transparent);border-radius:14px;padding:18px;margin:16px 0}
.meta{opacity:.7;font-size:.9rem}
.question{font-weight:700;font-size:1.1rem;line-height:1.8}
.answer{white-space:pre-wrap;line-height:2}
.sources{display:grid;gap:10px;margin:16px 0}
.source{display:flex;gap:10px;align-items:flex-start;line-height:1.7}
.source a{overflow-wrap:anywhere}
textarea{box-sizing:border-box;width:100%;min-height:76px;padding:10px;border-radius:9px;border:1px solid GrayText;background:Canvas;color:CanvasText;font:inherit}
.actions{display:flex;flex-wrap:wrap;gap:8px;margin-top:12px}
button{border:0;border-radius:9px;padding:10px 16px;font:inherit;cursor:pointer}
.approve{background:#176b45;color:white}.revise{background:#8a5b00;color:white}.reject{background:#922f2f;color:white}
button:disabled{opacity:.5;cursor:wait}
#status{padding:10px 0;white-space:pre-wrap}
.empty{padding:28px;text-align:center;opacity:.7}
</style>
</head>
<body>
<main>
<h1>بازبینی پاسخ‌های کیهان</h1>
<p class="intro">این پاسخ‌ها پیشنهادی و هنوز تأییدنشده‌اند. متن را با دقت بررسی کنید، منبع را باز کنید و فقط منابعی را علامت بزنید که واقعاً بررسی کرده‌اید. تأیید شما پاسخ را در بانک آزمایشی منتشر می‌کند، نه در سرویس عمومی.</p>
<div id="status" role="status">در حال دریافت موارد در انتظار بررسی…</div>
<div id="items"></div>
</main>
<script>
const statusBox=document.querySelector("#status");
const itemsBox=document.querySelector("#items");
function el(tag,text,className){
  const node=document.createElement(tag);
  if(text!==undefined) node.textContent=text;
  if(className) node.className=className;
  return node;
}
async function request(url,options){
  const response=await fetch(url,{credentials:"same-origin",...options});
  const type=response.headers.get("content-type")||"";
  if(!type.includes("application/json")) throw new Error("نشست ورود منقضی شده یا پاسخ سرویس معتبر نیست؛ صفحه را دوباره بارگذاری کنید.");
  const data=await response.json();
  if(!response.ok) throw new Error(data.error||"درخواست ناموفق بود.");
  return data;
}
async function decide(item,decision,verified,note,button){
  button.disabled=true;
  try{
    await request("/admin/reviews/"+encodeURIComponent(item.id)+"/decision",{
      method:"POST",
      headers:{"content-type":"application/json"},
      body:JSON.stringify({status:decision,verified_sources:verified,note})
    });
    statusBox.textContent="تصمیم ثبت شد.";
    await load();
  }catch(error){statusBox.textContent=error.message;button.disabled=false;}
}
function render(item){
  const card=el("article",undefined,"card");
  card.append(el("div","مورد "+item.item_id+" · "+item.category,"meta"));
  card.append(el("div",item.question,"question"));
  card.append(el("p",item.proposed_answer,"answer"));
  const heading=el("strong","منابع پیشنهادی — هر منبع را جداگانه بررسی کنید");
  card.append(heading);
  const sources=el("div",undefined,"sources");
  let parsed=[];
  try{parsed=JSON.parse(item.sources_json||"[]");}catch{}
  const checks=[];
  for(const source of parsed){
    const label=el("label",undefined,"source");
    const checkbox=el("input");
    checkbox.type="checkbox";
    let safeUrl="";
    try{const u=new URL(source.url);if(u.protocol==="https:")safeUrl=u.href;}catch{}
    if(safeUrl){
      const link=el("a",source.title||safeUrl);
      link.href=safeUrl;link.target="_blank";link.rel="noopener noreferrer";
      label.append(checkbox,link);
      checks.push({checkbox,title:source.title||safeUrl,url:safeUrl});
    }else{
      label.append(checkbox,el("span",(source.title||"منبع نامعتبر")+" — نشانی امن HTTPS نیست"));
    }
    sources.append(label);
  }
  card.append(sources);
  const note=el("textarea");
  note.placeholder="یادداشت بازبین؛ برای اصلاح یا رد، نوشتن یادداشت الزامی است.";
  note.setAttribute("aria-label","یادداشت بازبین");
  card.append(note);
  const actions=el("div",undefined,"actions");
  const approve=el("button","تأیید و انتشار در بانک آزمایشی","approve");
  const revise=el("button","نیازمند اصلاح","revise");
  const reject=el("button","رد پاسخ","reject");
  approve.type=revise.type=reject.type="button";
  approve.addEventListener("click",()=>{
    const verified=checks.filter(x=>x.checkbox.checked).map(({title,url})=>({title,url}));
    if(!verified.length){statusBox.textContent="برای تأیید، دست‌کم یک منبع را بازبینی و علامت‌گذاری کنید.";return;}
    if(!confirm("آیا متن پاسخ و منبع(های) انتخاب‌شده را شخصاً بررسی و تأیید می‌کنید؟"))return;
    decide(item,"approved",verified,note.value.trim(),approve);
  });
  revise.addEventListener("click",()=>{
    if(!note.value.trim()){statusBox.textContent="برای درخواست اصلاح، یادداشت بنویسید.";return;}
    decide(item,"needs_revision",[],note.value.trim(),revise);
  });
  reject.addEventListener("click",()=>{
    if(!note.value.trim()){statusBox.textContent="برای رد پاسخ، دلیل را بنویسید.";return;}
    if(!confirm("این پاسخ رد شود؟"))return;
    decide(item,"rejected",[],note.value.trim(),reject);
  });
  actions.append(approve,revise,reject);card.append(actions);
  return card;
}
async function load(){
  itemsBox.replaceChildren();
  statusBox.textContent="در حال دریافت موارد در انتظار بررسی…";
  try{
    const data=await request("/admin/reviews?status=pending&limit=100");
    statusBox.textContent="تعداد موارد در انتظار بررسی: "+data.items.length;
    if(!data.items.length){itemsBox.append(el("div","همهٔ موارد این فهرست بررسی شده‌اند.","empty"));return;}
    for(const item of data.items)itemsBox.append(render(item));
  }catch(error){statusBox.textContent=error.message;}
}
load();
</script>
</body>
</html>`;

async function authorizedReviewer(ctx, env) {
  if (!ctx?.access || typeof ctx.access.getIdentity !== "function") return false;
  const identity = await ctx.access.getIdentity();
  const email = typeof identity?.email === "string" ? identity.email.trim().toLowerCase() : "";
  const allowed = String(env.KIHAAN_REVIEWER_EMAILS || "").split(",")
    .map(value => value.trim().toLowerCase()).filter(Boolean);
  return Boolean(email && allowed.includes(email));
}

export default {
  async fetch(request, env, ctx) {
    const url = new URL(request.url);
    if (url.pathname === "/" || url.pathname === "/admin") {
      if (request.method !== "GET") {
        return new Response(JSON.stringify({ error: "Method not allowed." }), {
          status: 405,
          headers: JSON_HEADERS
        });
      }
      if (!env.KIHAAN_DB || !env.KIHAAN_REVIEWER_EMAILS) {
        return new Response(JSON.stringify({ error: "Review service is not configured." }), {
          status: 503,
          headers: JSON_HEADERS
        });
      }
      try {
        if (!await authorizedReviewer(ctx, env)) {
          return new Response(JSON.stringify({ error: "Access denied." }), {
            status: ctx?.access ? 403 : 401,
            headers: JSON_HEADERS
          });
        }
      } catch {
        return new Response(JSON.stringify({ error: "Authentication could not be verified." }), {
          status: 401,
          headers: JSON_HEADERS
        });
      }
      return new Response(REVIEW_CONSOLE, {
        headers: {
          "content-type": "text/html; charset=utf-8",
          "cache-control": "no-store",
          "content-security-policy": "default-src 'none'; script-src 'unsafe-inline'; style-src 'unsafe-inline'; connect-src 'self'; base-uri 'none'; form-action 'self'; frame-ancestors 'none'",
          "x-content-type-options": "nosniff",
          "x-frame-options": "DENY",
          "referrer-policy": "no-referrer"
        }
      });
    }

    if (!url.pathname.startsWith("/admin/reviews")) {
      return new Response(JSON.stringify({ error: "Not found." }), {
        status: 404,
        headers: JSON_HEADERS
      });
    }

    try {
      const result = await handleKihaanReviewRequest(request, env, ctx);
      return result || new Response(JSON.stringify({ error: "Not found." }), {
        status: 404,
        headers: JSON_HEADERS
      });
    } catch {
      return new Response(JSON.stringify({ error: "Review service unavailable." }), {
        status: 503,
        headers: JSON_HEADERS
      });
    }
  }
};
