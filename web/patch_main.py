#!/usr/bin/env python3
"""
web/patch_main.py - Dynamic patcher for web/main.js (Antigravity v2.43.0 Android UI).

Applies:
1. Android Bridge theme sync hooks (window.Android.getTheme / setTheme / setThemeByUser).
2. Original PC AuxPane v2 redesign (Search tabs/files/plugins/subagents/artifacts/tasks),
   header Overview floating popover button (Gqe -> OverviewToggleIconButton) on Mobile & Desktop,
   and built-in iframe Preview tab ("New Preview" / "Open in Preview", YEc) for localhost servers (#36).
3. Original PC Customizations (Smart Marketplace V3 + Custom Marketplaces | Installed + +Add menu & updates),
   Automations, and Android Application anchor inside Settings -> General.
4. Voice Mode, Microphone, Permissions Selector badge, Orchestrator Model Selection, /sdcard default path, and touch/menu fixes.
5. Global Root ErrorBoundary (__AgRootEB) above SettingsModal & Router.
6. Android host sandbox capability check (rOa()) so Android WebView never masquerades as desktop Linux with user namespaces.
7. Lexical composer Arabic/RTL BiDi isolation (agy-lexical-composer).
8. Gemini API Key (BYOK) in Settings -> Models + native Android relaunchApp().
9. Official plugin OAuth flow (listPluginAuthProviders, preferredSignInMode=1 local loopback redirect, window.Android.openUrl) and PDF.js error unmask.
10. Background WebView notification visibility gate (document.visibilityState === "hidden" || !document.hasFocus()).
11. Settings modal Skia OpenGL masked-surface fix (unmask settings-main-scroller, release modalScaleIn transform,
    avoid nested OW desktop scroller) & on-demand lazy mounting of inactive Settings screens (_agVis).
12. ConversationView Skia OpenGL maskImage bypass (lve / autoscroll-top-fade), visualViewport height guard (Yra / asa),
    and dvh -> vh fallback (_agDU + h-full) for Android 10/11 AOSP WebViews with Chromium < 108 (#33, #37).
"""

import os
import sys


def must_replace(content, old, new, label, expected_count=1):
    cnt = content.count(old)
    if cnt != expected_count:
        raise RuntimeError(f"[web-patch-2.43.0] expected count={expected_count} for {label}, got {cnt}")
    print(f"  [OK] {label}" + (f" (x{cnt})" if cnt > 1 else ""))
    return content.replace(old, new, expected_count)


LOADER_INIT_V3 = (
    'typeof window!=="undefined"&&!window.__agMpSmartV3&&(window.__agMpSmartV3=!0,window.__agLoadMarketplaceCatalog()=>{'
    'if(window.__agMpCatalog)return Promise.resolve(window.__agMpCatalog);'
    'if(window.__agMpCatalogPromise)return window.__agMpCatalogPromise;'
    'window.__agMpCatalogPromise=(async()=>{'
    'var base={featured:[],search:{customizations:[],groups:[]},details:{}};'
    'try{var r=await fetch("/marketplace_catalog.json");if(r.ok)base=await r.json()}catch(_e){}'
    'try{var ac=typeof AbortController!=="undefined"?new AbortController:null,tid=ac?setTimeout(()=>ac.abort(),3500):null,'
    'r2=await fetch("https://raw.githubusercontent.com/Yhoanes/antigravity-android-plugins/main/catalog.json",ac?{signal:ac.signal}:void 0);'
    'tid&&clearTimeout(tid);'
    'if(r2.ok){var rem=await r2.json();if(rem&&typeof rem==="object"){'
    'var rc=(rem.search&&rem.search.customizations)||[],bc=(base.search&&base.search.customizations)||[],rIds=new Set(rc.map(x=>x.id)),'
    'mc=rc.map(x=>Object.assign({_androidNative:!0},x)).concat(bc.filter(x=>!rIds.has(x.id))),'
    'rg2=(rem.search&&rem.search.groups)||[],bg=(base.search&&base.search.groups)||[],rgIds=new Set(rg2.map(x=>x.id)),'
    'mg=rg2.concat(bg.filter(x=>!rgIds.has(x.id))),'
    'bf=(base.featured||[]).filter(x=>x.id!=="android-featured-hero");'
    'base={schema:1,featured:bf,search:{customizations:mc,groups:mg},details:Object.assign({},base.details||{},rem.details||{})}'
    '}}}catch(_e2){}'
    'window.__agMpCatalog=base;return base})();'
    'return window.__agMpCatalogPromise})'
).replace("window.__agLoadMarketplaceCatalog()=>{", "window.__agLoadMarketplaceCatalog=()=>{")

NEW_MP_BLOCK_V3 = (
    'searchMarketplace:async z=>{' + LOADER_INIT_V3 + ';'
    'var _SMR=yia.file.messages.find(m=>m.name==="SearchMarketplaceResponse"),'
    '_q=(z.query??"").trim().toLowerCase(),_gid=z.groupId??"",_pt=z.pageToken??"",_mpName=z.marketplace??"";'
    'if(_mpName&&_mpName!=="default"){try{return await n(B=>B.searchMarketplace(Cc(yia,{query:z.query??"",groupId:_gid,pageToken:_pt,marketplace:_mpName})))}catch(_ce){return Pf(_SMR,{customizations:[],groups:[]},{ignoreUnknownFields:!0})}}'
    'var [_cat,_sr]=await Promise.all([window.__agLoadMarketplaceCatalog().catch(()=>null),_gid==="built-for-android"?Promise.resolve(null):n(B=>B.searchMarketplace(Cc(yia,{query:z.query??"",groupId:_gid,pageToken:_pt,marketplace:_mpName}))).catch(()=>null)]);'
    'try{var _allCat=(_cat&&_cat.search&&_cat.search.customizations)||[],_allGrps=(_cat&&_cat.search&&_cat.search.groups)||[],_hasLive=!!(_sr&&_sr.customizations&&_sr.customizations.length>0);'
    'if(_pt&&_hasLive){var _natRaw=_allCat.filter(x=>x._androidNative);if(_natRaw.length>0){var _natMsg=Pf(_SMR,{customizations:_natRaw,groups:[]},{ignoreUnknownFields:!0}),_nm=new Map((_natMsg.customizations||[]).map(x=>[x.id,x]));_sr.customizations=_sr.customizations.map(x=>_nm.get(x.id)||x)}return _sr}'
    'var _srcItems=_hasLive?_allCat.filter(x=>x._androidNative):_allCat,_srcGrps=_hasLive?_allGrps.filter(x=>x.id==="built-for-android"||x._androidNative):_allGrps;'
    'if(_gid){var _g=_allGrps.find(x=>x.id===_gid);_srcItems=_g?_srcItems.filter(x=>_g.memberIds&&_g.memberIds.includes(x.id)):[]}'
    'if(_q){_srcItems=_srcItems.filter(x=>(x.displayName||"").toLowerCase().includes(_q)||(x.id||"").toLowerCase().includes(_q)||(x.description||"").toLowerCase().includes(_q))}'
    'var _localMsg=Pf(_SMR,{customizations:_srcItems,groups:_q||_gid?[]:_srcGrps},{ignoreUnknownFields:!0});'
    'if(_hasLive){var _fullNatMsg=Pf(_SMR,{customizations:_allCat.filter(x=>x._androidNative),groups:[]},{ignoreUnknownFields:!0}),_natById=new Map((_fullNatMsg.customizations||[]).map(x=>[x.id,x])),_seen=new Set((_localMsg.customizations||[]).map(x=>x.id)),_merged=(_localMsg.customizations||[]).slice();'
    'for(var _it of _sr.customizations){var _rep=_natById.get(_it.id)||_it;if(!_seen.has(_rep.id)){_seen.add(_rep.id);_merged.push(_rep)}}'
    'var _gSeen=new Set((_localMsg.groups||[]).map(x=>x.id)),_mGrps=_q||_gid?[]:(_localMsg.groups||[]).slice();'
    'if(!_q&&!_gid&&_sr.groups){for(var _gp of _sr.groups){if(!_gSeen.has(_gp.id)){_gSeen.add(_gp.id);_mGrps.push(_gp)}}}'
    '_localMsg.customizations=_merged;_localMsg.groups=_mGrps;_localMsg.nextPageToken=_sr.nextPageToken||""}'
    'return _localMsg}catch(_e2){return _sr||Pf(_SMR,{customizations:[],groups:[]},{ignoreUnknownFields:!0})}},'
    'listCustomMarketplaces:async()=>n(z=>z.listCustomMarketplaces(Cc(Aia,{}))),'
    'addCustomMarketplace:async z=>n(B=>B.addCustomMarketplace(Cc(Bia,{source:z.source,gitRef:z.gitRef??"",sparsePaths:z.sparsePaths??[],autoSync:z.autoSync??!1,validateOnly:z.validateOnly??!1}))),'
    'syncCustomMarketplace:async z=>n(B=>B.syncCustomMarketplace(Cc(Cia,{name:z.name}))),'
    'removeCustomMarketplace:async z=>n(B=>B.removeCustomMarketplace(Cc(Dia,{name:z.name}))),'
    'getMarketplaceCustomization:async z=>{' + LOADER_INIT_V3 + ';'
    'var _GCR=Jia.file.messages.find(m=>m.name==="GetMarketplaceCustomizationResponse"),'
    '_cat=await window.__agLoadMarketplaceCatalog().catch(()=>null),_localItem=((_cat&&_cat.search&&_cat.search.customizations)||[]).find(x=>x.id===z.id),_localDet=(_cat&&_cat.details&&_cat.details[z.id])||(_localItem?{customization:_localItem}:null);'
    'if((_localItem&&_localItem._androidNative)||(_localDet&&_localDet.customization&&_localDet.customization._androidNative)){return Pf(_GCR,_localDet,{ignoreUnknownFields:!0})}'
    'try{var _gr=await n(B=>B.getMarketplaceCustomization(Cc(Jia,{id:z.id,includePreview:z.includePreview??!1})));if(_gr&&_gr.customization)return _gr}catch(_e){}'
    'return Pf(_GCR,_localDet||{},{ignoreUnknownFields:!0})},'
    'getMarketplaceBundles:async z=>{var _GBR=xia.file.messages.find(m=>m.name==="GetMarketplaceBundlesResponse");try{return await n(B=>B.getMarketplaceBundles(Cc(xia,{ids:z.ids??[]})))}catch(_e){return Pf(_GBR,{bundles:[],customizations:[]},{ignoreUnknownFields:!0})}},'
    'getMarketplaceFeatured:async()=>{' + LOADER_INIT_V3 + ';'
    'var _GFR=zia.file.messages.find(m=>m.name==="GetMarketplaceFeaturedResponse");'
    'try{var _fr=await n(z=>z.getMarketplaceFeatured(Cc(zia,{})));if(_fr&&_fr.featured&&_fr.featured.length>0)return _fr}catch(_e){}'
    'try{var _cat=await window.__agLoadMarketplaceCatalog();return Pf(_GFR,{featured:((_cat&&_cat.featured)||[]).filter(x=>x.id!=="android-featured-hero"),customizations:(_cat&&_cat.search&&_cat.search.customizations)||[]},{ignoreUnknownFields:!0})}catch(_e2){return Pf(_GFR,{featured:[],customizations:[]},{ignoreUnknownFields:!0})}},'
    'getOnboardingPersonas:async()=>n(z=>z.getOnboardingPersonas(Cc(Eia,{}))),'
    'detectExternalAgentMigrations:async()=>n(z=>z.detectExternalAgentMigrations(Cc(Fia,{}))),'
    'importExternalAgentMigrations:async z=>n(B=>B.importExternalAgentMigrations(Cc(Gia,{selectedItemIds:z.selectedItemIds,selectedSessionIds:z.selectedSessionIds}))),'
    'getMarketplacePluginUpdates:async z=>n(B=>B.getMarketplacePluginUpdates(Cc(Hia,{}),z?.signal?{signal:z.signal}:void 0)),'
    'dismissMarketplacePluginUpdates:async z=>n(B=>B.dismissMarketplacePluginUpdates(Cc(Iia,{ids:z?.ids??[]}))),'
    'installCustomization:async z=>{' + LOADER_INIT_V3 + ';'
    'var _ICR=Kia.file.messages.find(m=>m.name==="InstallCustomizationResponse"),'
    '_cat=await window.__agLoadMarketplaceCatalog().catch(()=>null),_c=((_cat&&_cat.search&&_cat.search.customizations)||[]).find(x=>x.id===z.id),_pname=(z.id||"").split("/").pop(),_url=(_c&&_c.source&&_c.source.archive&&_c.source.archive.url)||"",_mp=(_c&&_c.marketplace)||"antigravity-plugins-official",_ver=(_c&&_c.version)||"1.0.0",_isNat=!!(_c&&_c._androidNative)||["agy-video-studio","agy-office-studio","agy-device-hub","craft-anything","chrome-devtools-plugin","android-cli-plugin","science"].includes(_pname);'
    'if(_isNat&&window.Android&&window.Android.installMarketplacePlugin){try{var _njr=JSON.parse(window.Android.installMarketplacePlugin(_pname,_url,z.id,_mp,_ver));await new Promise(r=>setTimeout(r,350));return Pf(_ICR,_njr,{ignoreUnknownFields:!0})}catch(_ne){}}'
    'try{var _ir=await n(B=>B.installCustomization(Cc(Kia,{id:z.id,bundleId:z.bundleId,isUpgrade:z.isUpgrade,excludedMemberIds:z.excludedMemberIds??[]})));if(_ir&&_ir.success){try{window.Android&&window.Android.postProcessInstalledPlugin&&window.Android.postProcessInstalledPlugin(_pname)}catch(_pe){}return _ir}}catch(_e){}'
    'try{if(window.Android&&window.Android.installMarketplacePlugin){var _jr=JSON.parse(window.Android.installMarketplacePlugin(_pname,_url,z.id,_mp,_ver));await new Promise(r=>setTimeout(r,350));return Pf(_ICR,_jr,{ignoreUnknownFields:!0})}}catch(_e2){return Pf(_ICR,{success:!1,message:String(_e2)},{ignoreUnknownFields:!0})}'
    'return Pf(_ICR,{success:!1,message:"Marketplace install unavailable"},{ignoreUnknownFields:!0})},'
)


def apply_application_tab_patch(content):
    content = must_replace(
        content,
        'Shortcuts:e8,Voice:e8,Import:e8,App:{feature:{visible:!1},applyFirst:[{runtimeGating:{host:[ej.Electron,ej.Web.Desktop.RemoteControl,ej.Web.Mobile.RemoteControl]},feature:{visible:!0}}],important:[d8]}}',
        'Shortcuts:e8,Voice:e8,Import:e8,App:{feature:{visible:!0}}}',
        "App_visible_feature",
    )
    content = must_replace(
        content,
        'Iff={App:{feature:{visible:!1}}}',
        'Iff={App:{feature:{visible:!0}}}',
        "Iff_App_visible",
    )
    content = must_replace(
        content,
        'I.createElement(bX,{screen:"General"}),I.createElement(QWc,null),f&&I.createElement(I.Fragment,null,I.createElement(bX,{screen:"App"}),I.createElement(MWc,null))',
        'I.createElement(bX,{screen:"General"}),I.createElement(QWc,null),I.createElement("div",{id:"agy-application-settings-anchor",className:"flex flex-col gap-8 w-full"}),f&&I.createElement(I.Fragment,null,I.createElement(bX,{screen:"App"}),I.createElement(MWc,null))',
        "application_settings_anchor",
    )
    content = must_replace(
        content,
        'var bQc=({title:a})=>{var b=Nd().core.notificationService,c=(0,I.useCallback)(async()=>{var k=e,l=e;try{l(await k(b.openPreferences()))}finally{k()}},[b])',
        'var bQc=({title:a})=>{var b=Nd().core.notificationService,c=(0,I.useCallback)(async()=>{try{if(window.Android&&typeof window.Android.openAppSettings==="function"){window.Android.openAppSettings();return}}catch(_e){}var k=e,l=e;try{l(await k(b.openPreferences()))}finally{k()}},[b])',
        "app_notifications_android_settings",
    )
    return content


def apply_android_sandbox_capability_patch(content):
    return must_replace(
        content,
        "rOa=()=>Tqa()?!1:qt()||oOa()||qOa()",
        'rOa=()=>Tqa()||typeof window!=="undefined"&&window.Android||typeof navigator!=="undefined"&&navigator.userAgent.toLowerCase().includes("android")?!1:qt()||oOa()||qOa()',
        "rOa_android_sandbox_unsupported",
    )


def apply_lexical_composer_bidi_patch(content):
    return must_replace(
        content,
        "[&_p]:[unicode-bidi:plaintext] [&_li]:[unicode-bidi:plaintext]",
        "agy-lexical-composer",
        "lexical_composer_bidi_isolate",
    )


def apply_gemini_api_key_patch(content):
    content = must_replace(
        content,
        'geminiApiKeys:{feature:{enabled:!1},applyAll:[{runtimeGating:{host:[ej.Electron]},\nfeature:{enabled:!0}}],important:[{runtimeGating:{customFlag:"cli-hosted-session"},feature:null}]}',
        'geminiApiKeys:{feature:{enabled:!0},important:[{runtimeGating:{customFlag:"cli-hosted-session"},feature:null}]}',
        "geminiApiKeys_enabled",
    )
    content = must_replace(
        content,
        'function kOc({isActive:a,flushDraftRef:b}){var c=Un(),d=YC(),f=Kl(),{logEvent:g}=zL(),h=wL().product.nameShort,k=wk().get("electronNativeFeature")?.relaunchApp,',
        'function kOc({isActive:a,flushDraftRef:b}){var c=Un(),d=YC(),f=Kl(),{logEvent:g}=zL(),h=wL().product.nameShort,k=wk().get("electronNativeFeature")?.relaunchApp??(typeof window!=="undefined"&&window.Android&&typeof window.Android.relaunchApp==="function"?()=>Promise.resolve(window.Android.relaunchApp()):void 0),',
        "kOc_android_relaunchApp",
    )
    return content


def apply_plugin_oauth_and_pdf_patch(content):
    content = must_replace(
        content,
        'function Igf(a){Gm(window,a,"_blank","noopener,noreferrer")}',
        'function Igf(a){try{if(typeof a==="string"&&/^https?:\\/\\//i.test(a)&&typeof window!=="undefined"&&window.Android&&typeof window.Android.openUrl==="function"){window.Android.openUrl(a);return}}catch(_e){}Gm(window,a,"_blank","noopener,noreferrer")}',
        "Igf_android_openUrl",
    )
    content = must_replace(
        content,
        'function vp(a){typeof window!=="undefined"&&Gm(window,a,"_blank","noopener,noreferrer")}',
        'function vp(a){if(typeof window!=="undefined"){try{if(typeof a==="string"&&/^https?:\\/\\//i.test(a)&&window.Android&&typeof window.Android.openUrl==="function"){window.Android.openUrl(a);return}}catch(_e){}Gm(window,a,"_blank","noopener,noreferrer")}}',
        "vp_android_openUrl",
    )
    content = must_replace(
        content,
        'var k$e={feature:1,applyAll:[{runtimeGating:{host:[ej.Extension.VsCode],customFlag:"platform-web"},feature:2}],applyFirst:[{runtimeGating:{host:[ej.Web,ej.Extension.Cider]},feature:2}]};',
        'var k$e={feature:1};',
        "k$e_android_local_oauth_redirect",
    )
    content = must_replace(
        content,
        "function cDf({viewerRef:a,state:b,defaultFitMode:c,documentKey:d,setActiveFitMode:f,setIsInitialFitPending:g}){var h=(0,I.useRef)(null);(0,I.useEffect)(()=>{var k=",
        "function cDf({viewerRef:a,state:b,defaultFitMode:c,documentKey:d,setActiveFitMode:f,setIsInitialFitPending:g}){var h=(0,I.useRef)(null);(0,I.useEffect)(()=>{if(b?.error){g(!1);return}var k=",
        "cDf_pdf_error_unmask",
    )
    return content


def apply_notification_visibility_patch(content):
    return must_replace(
        content,
        'else if(typeof document==="undefined"||!document.hasFocus()){try{var g=new Notification(a.title',
        'else if(typeof document==="undefined"||document.visibilityState==="hidden"||!document.hasFocus()){try{var g=new Notification(a.title',
        "notification_visibility",
    )


def apply_settings_modal_gpu_and_lazy_patch(content):
    # 1. Release modalScaleIn transform after the 200ms entrance animation finishes so Android WebView
    #    does not pin a permanent full-dialog cc::TransformNode offscreen surface.
    content = must_replace(
        content,
        '          @keyframes modalScaleIn {\\n            from { opacity: 0; transform: scale(0.95); }\\n            to { opacity: 1; transform: scale(1); }\\n          }\\n          .animate-modalFadeIn {\\n            animation: modalFadeIn 200ms cubic-bezier(0.16, 1, 0.3, 1) forwards;\\n          }\\n          .animate-backdropFadeIn {\\n            animation: modalFadeIn 200ms cubic-bezier(0.16, 1, 0.3, 1) forwards;\\n          }\\n          .animate-modalScaleIn {\\n            animation: modalScaleIn 200ms cubic-bezier(0.16, 1, 0.3, 1) forwards;\\n          }',
        '          @keyframes modalScaleIn {\\n            from { opacity: 0; transform: scale(0.95); }\\n            to { opacity: 1; transform: none; }\\n          }\\n          .animate-modalFadeIn {\\n            animation: modalFadeIn 200ms cubic-bezier(0.16, 1, 0.3, 1) forwards;\\n          }\\n          .animate-backdropFadeIn {\\n            animation: modalFadeIn 200ms cubic-bezier(0.16, 1, 0.3, 1) forwards;\\n          }\\n          .animate-modalScaleIn {\\n            animation: modalScaleIn 200ms cubic-bezier(0.16, 1, 0.3, 1);\\n          }',
        "modalScaleIn_release_transform",
    )
    # 2. Only make OW its own scroll container on Mobile Settings (YGc === true); on Tablet/Desktop
    #    settings-main-scroller is already the scroll container, preventing an unclipped >4800px nested layer.
    content = must_replace(
        content,
        'l=I.useContext(YGc);f=sj("w-full bg-transparent",f?"h-full overflow-y-auto":"");',
        'l=I.useContext(YGc);f=sj("w-full bg-transparent",f&&l?"h-full overflow-y-auto":"");',
        "OW_avoid_nested_desktop_scroller",
    )
    # 3. Track visited screens in SettingsModal so opening Settings mounts only the active tab instead of all ~17 tabs at once.
    content = must_replace(
        content,
        '(0,I.useEffect)(()=>{S&&R.fireEvent("settings_page_viewed",{extra:{screen:H}})},[R,S,H]);C=DM();',
        '(0,I.useEffect)(()=>{S&&R.fireEvent("settings_page_viewed",{extra:{screen:H}})},[R,S,H]);var _agVis=(0,I.useRef)(null);_agVis.current||(_agVis.current=new Set);_agVis.current.add(H);_agVis.current.add(d);var _agHas=W=>_agVis.current.has(W);C=DM();',
        "settings_visited_screens_tracker",
    )
    # 4. Remove inline maskImage offscreen RenderSurface on settings-main-scroller (fixes black pane when
    #    General height exceeds Android WebView Skia OpenGL Max surface area) and lazy-mount inactive screens.
    content = must_replace(
        content,
        'second:I.createElement("div",{className:"relative w-full h-full min-h-0 flex-grow flex flex-col"},I.createElement("div",{ref:x,onScroll:O,"data-testid":"settings-main-scroller",className:"flex w-full h-full overflow-auto min-h-0",style:{maskImage:L.top&&L.bottom?"linear-gradient(to bottom, transparent, black 8px, black calc(100% - 8px), transparent)":L.top?"linear-gradient(to bottom, transparent, black 8px)":\nL.bottom?"linear-gradient(to bottom, black calc(100% - 8px), transparent)":void 0}},I.createElement("div",{className:"grow w-full"},I.createElement(hFc,null),f?I.createElement(HWc,null):I.createElement(I.Fragment,null,g&&I.createElement("div",{style:{display:d==="Project General"||d==="Project Folders"||d==="Project Agent"?"block":"none"}},I.createElement(j0c,null)),I.createElement("div",{style:{display:H==="Account"?"block":"none"}},I.createElement(tKc,{isActive:a&&H==="Account"})),I.createElement("div",\n{style:{display:H==="General"?"block":"none"}},I.createElement(hXc,{isActive:H==="General"})),I.createElement("div",{style:{display:d==="Appearance"?"block":"none"}},I.createElement(HKc,null)),D&&I.createElement(D,{key:d,navigation:E}),m&&h&&I.createElement("div",{style:{display:d==="Jetski Chat"?"block":"none"}},I.createElement(h,null)),I.createElement("div",{style:{display:d==="Notifications"?"block":"none"}},I.createElement(dQc,null)),I.createElement("div",{style:{display:d==="Customizations"?\n"block":"none"}},I.createElement($Xc,null)),I.createElement("div",{style:{display:d==="Automations"?"block":"none",paddingRight:"2.5rem"}},I.createElement(tLe,null)),v&&I.createElement("div",{style:{display:d==="Browser"?"block":"none"}},I.createElement(wLc,null)),I.createElement("div",{style:{display:d==="Permissions"?"block":"none"}},I.createElement(JRc,{isActive:a&&d==="Permissions"})),u&&I.createElement("div",{style:{display:d==="Voice"?"block":"none"}},I.createElement(rTc,null)),q&&I.createElement("div",{style:{display:d==="Import"?"block":"none"}},I.createElement(bOc,{isActive:a&&d==="Import"})),l&&I.createElement("div",\n{style:{display:d==="Provide Feedback"?"block":"none"}},I.createElement(PNc,null)),I.createElement("div",{style:{display:d==="Shortcuts"?"block":"none"}},I.createElement(KSc,{isActive:d==="Shortcuts"})),r&&I.createElement("div",{style:{display:y&&d==="Models"?"block":"none"}},I.createElement(aQc,{isActive:a&&y&&d==="Models"})),t&&I.createElement("div",{style:{display:H==="Usage"?"block":"none"}},I.createElement(qTc,{isActive:a&&H==="Usage"})),I.createElement("div",{style:{display:d==="Developer"?\n"block":"none"}},I.createElement(uNc,null)),',
        'second:I.createElement("div",{className:"relative w-full h-full min-h-0 flex-grow flex flex-col"},I.createElement("div",{ref:x,onScroll:O,"data-testid":"settings-main-scroller",className:"block w-full h-full overflow-y-auto overflow-x-hidden min-h-0"},I.createElement("div",{className:"grow w-full"},I.createElement(hFc,null),f?I.createElement(HWc,null):I.createElement(I.Fragment,null,g&&(_agHas("Project General")||_agHas("Project Folders")||_agHas("Project Agent"))&&I.createElement("div",{style:{display:d==="Project General"||d==="Project Folders"||d==="Project Agent"?"block":"none"}},I.createElement(j0c,null)),_agHas("Account")&&I.createElement("div",{style:{display:H==="Account"?"block":"none"}},I.createElement(tKc,{isActive:a&&H==="Account"})),_agHas("General")&&I.createElement("div",{style:{display:H==="General"?"block":"none"}},I.createElement(hXc,{isActive:H==="General"})),_agHas("Appearance")&&I.createElement("div",{style:{display:d==="Appearance"?"block":"none"}},I.createElement(HKc,null)),D&&I.createElement(D,{key:d,navigation:E}),m&&h&&_agHas("Jetski Chat")&&I.createElement("div",{style:{display:d==="Jetski Chat"?"block":"none"}},I.createElement(h,null)),_agHas("Notifications")&&I.createElement("div",{style:{display:d==="Notifications"?"block":"none"}},I.createElement(dQc,null)),_agHas("Customizations")&&I.createElement("div",{style:{display:d==="Customizations"?"block":"none"}},I.createElement($Xc,null)),_agHas("Automations")&&I.createElement("div",{style:{display:d==="Automations"?"block":"none",paddingRight:"2.5rem"}},I.createElement(tLe,null)),v&&_agHas("Browser")&&I.createElement("div",{style:{display:d==="Browser"?"block":"none"}},I.createElement(wLc,null)),_agHas("Permissions")&&I.createElement("div",{style:{display:d==="Permissions"?"block":"none"}},I.createElement(JRc,{isActive:a&&d==="Permissions"})),u&&_agHas("Voice")&&I.createElement("div",{style:{display:d==="Voice"?"block":"none"}},I.createElement(rTc,null)),q&&_agHas("Import")&&I.createElement("div",{style:{display:d==="Import"?"block":"none"}},I.createElement(bOc,{isActive:a&&d==="Import"})),l&&_agHas("Provide Feedback")&&I.createElement("div",{style:{display:d==="Provide Feedback"?"block":"none"}},I.createElement(PNc,null)),_agHas("Shortcuts")&&I.createElement("div",{style:{display:d==="Shortcuts"?"block":"none"}},I.createElement(KSc,{isActive:d==="Shortcuts"})),r&&_agHas("Models")&&I.createElement("div",{style:{display:y&&d==="Models"?"block":"none"}},I.createElement(aQc,{isActive:a&&y&&d==="Models"})),t&&_agHas("Usage")&&I.createElement("div",{style:{display:H==="Usage"?"block":"none"}},I.createElement(qTc,{isActive:a&&H==="Usage"})),_agHas("Developer")&&I.createElement("div",{style:{display:d==="Developer"?"block":"none"}},I.createElement(uNc,null)),',
        "settings_scroller_unmask_and_lazy_tabs",
    )
    return content


def apply_chat_conversation_gpu_and_viewport_patch(content):
    # 1. Enable upstream's non-maskImage top gradient overlay (autoscroll-top-fade) on Android in
    #    ConversationView AutoScroll and prevent Mzd from pinning offscreen maskImage surfaces
    #    on Android WebView Skia OpenGL.
    content = must_replace(
        content,
        'function lve(){return typeof CSS!=="undefined"&&typeof CSS.supports==="function"&&CSS.supports("-webkit-hyphens","none")}',
        'function lve(){return typeof window!=="undefined"&&(!!window.Android||typeof navigator!=="undefined"&&navigator.userAgent.toLowerCase().includes("android"))||typeof CSS!=="undefined"&&typeof CSS.supports==="function"&&CSS.supports("-webkit-hyphens","none")}',
        "lve_android_autoscroll_overlay_fade",
    )
    content = must_replace(
        content,
        "C=H=>{H!==x&&(x=H,l.style.maskImage=H,l.style.webkitMaskImage=H)},",
        'C=H=>{if(typeof window!=="undefined"&&window.Android)return;H!==x&&(x=H,l.style.maskImage=H,l.style.webkitMaskImage=H)},',
        "Mzd_android_skip_maskImage_surface",
    )
    # 2. Guard Yra() (visualViewport.height) against collapsed/stale viewport heights on Android 11
    #    custom ROMs & landscape transitions so .agy-shell never shrinks below 180px or when no input is focused.
    content = must_replace(
        content,
        'function Yra(){var a=typeof window!=="undefined"?window.visualViewport:null;if(a&&Xra(a)&&a.height>0&&!(a.height>=Math.max(typeof document!=="undefined"?document.documentElement?.clientHeight||0:0,window.innerHeight,a.height+a.offsetTop)-1))return a.height}',
        'function _agHasEditableFocus(){if(typeof document==="undefined")return!1;var b=document.activeElement;if(!b||b===document.body||b===document.documentElement)return!1;var c=(b.tagName||"").toUpperCase();return c==="INPUT"||c==="TEXTAREA"||b.isContentEditable===!0||!!(b.closest&&b.closest(\'[contenteditable="true"],[role="textbox"]\'))}function Yra(){var a=typeof window!=="undefined"?window.visualViewport:null;if(a&&Xra(a)&&a.height>=140&&!(typeof window!=="undefined"&&window.Android&&(a.height<180||!_agHasEditableFocus()))&&!(a.height>=Math.max(typeof document!=="undefined"?document.documentElement?.clientHeight||0:0,window.innerHeight,a.height+a.offsetTop)-1))return a.height}',
        "Yra_android_visualViewport_height_guard",
    )
    content = must_replace(
        content,
        'var Ck=new Set,Dk;function Ek(){$ra();Ck.forEach(a=>{a()})}function asa(a){var b=typeof window!=="undefined"?window.visualViewport:null;b&&Ck.size===0&&!Dk&&($ra(),b.addEventListener("resize",Ek),b.addEventListener("scroll",Ek),window.addEventListener("resize",Ek),Dk=()=>{b.removeEventListener("resize",Ek);b.removeEventListener("scroll",Ek);window.removeEventListener("resize",Ek)});Ck.add(a);return',
        'var Ck=new Set,Dk;function Ek(){$ra();Ck.forEach(a=>{a()})}function _agFk(){Ek();setTimeout(Ek,0)}function asa(a){var b=typeof window!=="undefined"?window.visualViewport:null;b&&Ck.size===0&&!Dk&&($ra(),b.addEventListener("resize",Ek),b.addEventListener("scroll",Ek),window.addEventListener("resize",Ek),window.addEventListener("focusin",_agFk),window.addEventListener("focusout",_agFk),Dk=()=>{b.removeEventListener("resize",Ek);b.removeEventListener("scroll",Ek);window.removeEventListener("resize",Ek);window.removeEventListener("focusin",_agFk);window.removeEventListener("focusout",_agFk)});Ck.add(a);return',
        "asa_focus_recheck_visualViewport",
    )
    # 3. Chromium < 108 (Android 10/11 AOSP WebView) dvh -> vh / h-full fallbacks (#33 & #37):
    content = must_replace(
        content,
        'className:"relative w-screen h-[100dvh] overflow-hidden"',
        'className:"relative w-screen h-full h-[100dvh] overflow-hidden"',
        "root_container_h_full_fallback",
    )
    content = must_replace(
        content,
        'className:"flex flex-col items-center justify-center h-[100dvh] p-10 bg-editor text-foreground"',
        'className:"flex flex-col items-center justify-center h-full h-[100dvh] p-10 bg-editor text-foreground"',
        "error_screen_h_full_fallback",
    )
    content = must_replace(
        content,
        'className:"flex h-[100dvh] w-screen flex-col overflow-hidden bg-background"',
        'className:"flex h-full h-[100dvh] w-screen flex-col overflow-hidden bg-background"',
        "standalone_terminal_h_full_fallback",
    )
    content = must_replace(
        content,
        "height:C||A?`calc(100dvh - ${C+A}px)`:\"100dvh\"",
        "height:C||A?`calc(100${_agDU} - ${C+A}px)`:`100${_agDU}`",
        "inline_style_calc_100dvh",
    )
    content = must_replace(
        content,
        'style:{height:"100dvh",width:"100vw"}',
        "style:{height:`100${_agDU}`,width:\"100vw\"}",
        "inline_style_100dvh",
    )
    content = must_replace(
        content,
        '"var(--fastpick-max-list-h, min(50vh, calc(100dvh - 5rem)))"',
        '`var(--fastpick-max-list-h, min(50vh, calc(100${_agDU} - 5rem)))`',
        "inline_style_fastpick_100dvh",
    )
    content = must_replace(content, '"95dvh"', '`95${_agDU}`', "inline_95dvh", expected_count=1)
    content = must_replace(content, '"90dvh"', '`90${_agDU}`', "inline_90dvh", expected_count=1)
    content = must_replace(content, '"85dvh"', '`85${_agDU}`', "inline_85dvh", expected_count=3)
    content = must_replace(content, '"80dvh"', '`80${_agDU}`', "inline_80dvh", expected_count=2)
    content = must_replace(content, '"75dvh"', '`75${_agDU}`', "inline_75dvh", expected_count=1)
    # 4. Prevent Chromium cc::TileManager GPU tile memory exhaustion (#33, #37, #38):
    #    remove maskImage offscreen RenderSurface allocations on virtualized conversation
    #    list scrollers, VerticalScrollFade (vJ), and KEe command output, and set
    #    visibility:hidden on the closed mobile sidebar drawer once its slide-out finishes.
    content = must_replace(
        content,
        'style:{scrollbarWidth:"none",msOverflowStyle:"none",maskImage:d,WebkitMaskImage:d}},a)};vJ.displayName="VerticalScrollFade";',
        'style:{scrollbarWidth:"none",msOverflowStyle:"none"}},a)};vJ.displayName="VerticalScrollFade";',
        "VerticalScrollFade_no_gpu_mask",
    )
    content = must_replace(
        content,
        'ta-testid":"conversation-list-sidebar",["data-sidebar-scroll-container"]:l?void 0:"true",\nclassName:sj("relative w-full",!l&&"h-full overflow-y-auto overscroll-none outline-none",h),style:{maskImage:!l&&va.bottom&&mb.length===0?"linear-gradient(to bottom, black calc(100% - 32px), transparent)":void 0}},',
        'ta-testid":"conversation-list-sidebar",["data-sidebar-scroll-container"]:l?void 0:"true",\nclassName:sj("relative w-full",!l&&"h-full overflow-y-auto overscroll-none outline-none",h)},',
        "conversation_list_sidebar_no_gpu_mask",
    )
    content = must_replace(
        content,
        'tabIndex:-1,onScroll:h,className:sj("relative flex-1 min-h-0 overflow-y-auto outline-none flex flex-col",!b&&"py-3"),style:{gap:b?void 0:A,maskImage:y&&g.bottom?"linear-gradient(to bottom, transparent, black 24px, black calc(100% - 24px), transparent)":y?"linear-gradient(to bottom, transparent, black 24px)":g.bottom?"linear-gradient(to bottom, black calc(100% - 24px), transparent)":void 0}},',
        'tabIndex:-1,onScroll:h,className:sj("relative flex-1 min-h-0 overflow-y-auto outline-none flex flex-col",!b&&"py-3"),style:{gap:b?void 0:A}},',
        "sidebar_scroll_container_no_gpu_mask",
    )
    content = must_replace(
        content,
        'I.createElement("div",{ref:n,onScroll:Q,className:"w-full h-full overflow-y-auto",style:{contain:"strict",\nmaskImage:d}},',
        'I.createElement("div",{ref:n,onScroll:Q,className:"w-full h-full overflow-y-auto",style:{contain:"strict"}},',
        "KEe_command_scroller_no_gpu_mask",
    )
    content = must_replace(
        content,
        'I.createElement("div",{className:"absolute inset-0 z-40 bg-black/40",style:{opacity:h?1:0,\npointerEvents:h?"auto":"none",transition:ba?void 0:"opacity 300ms var(--ease-expo-out)"},onClick:()=>ma(XMa(!1)),"aria-hidden":"true","data-browser-occluder":h?"true":void 0,"data-testid":"sidebar-popover-backdrop"}),I.createElement("div",{className:"surface-opaque absolute inset-y-0 left-0 z-50 flex flex-col bg-background border-r border-border shadow-xl max-w-[85%]",style:{width:g,transform:h?"translateX(0)":"translateX(-100%)",pointerEvents:h?"auto":"none",transition:ba?void 0:"transform 300ms var(--ease-expo-out)"},\nrole:"dialog","aria-modal":"true","aria-hidden":!h},a)',
        'I.createElement("div",{className:"absolute inset-0 z-40 bg-black/40",style:{opacity:h?1:0,visibility:h?"visible":"hidden",\npointerEvents:h?"auto":"none",transition:ba?void 0:h?"opacity 300ms var(--ease-expo-out), visibility 0s":"opacity 300ms var(--ease-expo-out), visibility 0s 300ms"},onClick:()=>ma(XMa(!1)),"aria-hidden":"true","data-browser-occluder":h?"true":void 0,"data-testid":"sidebar-popover-backdrop"}),I.createElement("div",{className:"surface-opaque absolute inset-y-0 left-0 z-50 flex flex-col bg-background border-r border-border shadow-xl max-w-[85%]",style:{width:g,visibility:h?"visible":"hidden",transform:h?"translateX(0)":"translateX(-100%)",pointerEvents:h?"auto":"none",transition:ba?void 0:h?"transform 300ms var(--ease-expo-out), visibility 0s":"transform 300ms var(--ease-expo-out), visibility 0s 300ms"},\nrole:"dialog","aria-modal":"true","aria-hidden":!h},a)',
        "mobile_sidebar_drawer_hidden_when_closed",
    )
    # 5. Prevent conversation-view flex/container-type:size 0px height collapse on Android 10/11 WebViews (#33, #39, #40):
    content = must_replace(
        content,
        'className:"relative self-stretch flex-grow basis-0 min-h-0",style:m.scrollArea',
        'className:"relative self-stretch flex-grow basis-0 min-h-0 flex flex-col",style:m.scrollArea',
        "Dve_conversation_scrollArea_flex_col",
    )
    content = must_replace(
        content,
        'style:{...z.style,containerType:"size"}',
        'style:{...z.style,containerType:_agNoCqh?"normal":"size"}',
        "ove_autoscroll_viewport_containerType_guard",
    )
    content = must_replace(
        content,
        "function gxd(a){return`calc(75cqh - ${a}px)`}",
        "function gxd(a){return`calc(75${_agCU} - ${a}px)`}",
        "gxd_cqh_fallback",
    )
    content = must_replace(
        content,
        'minHeight:"50cqh"',
        "minHeight:`50${_agCU}`",
        "minHeight_50cqh_fallback",
    )
    content = must_replace(
        content,
        "height:`calc(100cqh - ${E.reservedOffsetPx}px)`",
        "height:`calc(100${_agCU} - ${E.reservedOffsetPx}px)`",
        "detached_spacer_100cqh_fallback",
    )
    return content


def apply_cloud_stream_retry_patch(content):
    # Give slow Cloud ACE uVM boots enough time before Xda declares trajectory_not_found
    # and N5d dismisses/clears the open conversation view.
    content = must_replace(
        content,
        "if(Wda(H)){if(B++,B>=5){try{x?.(H,b)}catch(M){}u?.(String(H));k=!1}}",
        "if(Wda(H)){if(B++,B>=20){try{x?.(H,b)}catch(M){}u?.(String(H));k=!1}}",
        "Xda_cloud_not_found_retry_limit",
    )
    return content


def apply_cloud_visibility_and_has_guard_patch(content):
    # 1. Prevent Aze() from dropping Cloud conversations that have no projectId,
    #    belong to "outside-of-project", or arrive while readProjects is still loading.
    content = must_replace(
        content,
        'return l?.cloud?!(!m||!d.has(m)):k||!m||m==="outside-of-project"||c.has(m)',
        'return l?.cloud?(!m||m==="outside-of-project"||f||d.has(m)||c.has(m)||k):k||!m||m==="outside-of-project"||c.has(m)',
        "Aze_show_cloud_conversations",
    )
    # 2. Guard :has() inside bte step-row querySelectorAll for Chromium < 105 WebViews,
    #    preserving descendant [data-step-rows] exclusion so scroll-anchor compensation stays accurate.
    content = must_replace(
        content,
        'L=(0,I.useCallback)(()=>b.current?.querySelectorAll(\'[data-step-list] > :not([data-step-rows]):not(:has([data-step-rows])):not([role="separator"]), [data-step-rows] > :not([role="separator"])\')??[],[b])',
        'L=(0,I.useCallback)(()=>{var ha=b.current;if(!ha)return[];try{return ha.querySelectorAll(\'[data-step-list] > :not([data-step-rows]):not(:has([data-step-rows])):not([role="separator"]), [data-step-rows] > :not([role="separator"])\')}catch(_e){return Array.from(ha.querySelectorAll(\'[data-step-list] > :not([data-step-rows]):not([role="separator"]), [data-step-rows] > :not([role="separator"])\')).filter(_el=>_el.parentElement?.hasAttribute("data-step-rows")||!_el.querySelector("[data-step-rows]"))}},[b])',
        "bte_guard_has_selector",
    )
    # 3. Guard :has() inside AuxPane tab strip scrollIntoViewQuery for Chromium < 105 WebViews.
    content = must_replace(
        content,
        'scrollIntoViewQuery:ra?\'[data-testid="side-panel-pending-terminal-tab"]\':Za?`.agy-aux-tab:has(> [data-tab-id="${CSS.escape(Za)}"])`:',
        'scrollIntoViewQuery:ra?\'[data-testid="side-panel-pending-terminal-tab"]\':Za?(_agHasSup?`.agy-aux-tab:has(> [data-tab-id="${CSS.escape(Za)}"])`:`[data-tab-id="${CSS.escape(Za)}"]`):',
        "auxPane_guard_has_selector",
    )
    return content


def patch_main(file_path):
    if not os.path.isfile(file_path):
        print(f"[web-patch-2.43.2] file not found: {file_path}", file=sys.stderr)
        return False

    with open(file_path, "r", encoding="utf-8") as f:
        content = f.read()

    if (
        "_agDU=" in content
        and "_agNoCqh=" in content
        and "Android.getTheme" in content
        and "__agMpSmartV3" in content
        and "__AgRootEB" in content
        and "agy-application-settings-anchor" in content
        and "I.createElement(Gqe,null),r!==void 0" in content
        and 'userAgent.toLowerCase().includes("android")?!1:qt()' in content
        and 'case "Automations":return I.createElement(tLe,null);' in content
        and "agy-lexical-composer" in content
        and 'geminiApiKeys:{feature:{enabled:!0}' in content
        and "window.Android.relaunchApp" in content
        and "window.Android.openUrl" in content
        and "if(b?.error){g(!1);return}" in content
        and 'document.visibilityState==="hidden"||!document.hasFocus()' in content
        and "_agVis" in content
        and "_agHasEditableFocus" in content
        and "visibility 0s 300ms" in content
        and 'l?.cloud?(!m||m==="outside-of-project"||f||d.has(m)||c.has(m)||k)' in content
    ):
        print("[web-patch-2.43.2] main.js already patched (v2.43.2 Android UI + Preview + Cloud Conversations + GPU Tile & Flex Containment Fix)")
        return True

    # 0. Top-level viewport & container query unit helpers (_agDU, _agNoCqh, _agCU, _agHasSup)
    content = must_replace(
        content,
        "(function(){'use strict';var xa;",
        '(function(){\'use strict\';var _agDU=typeof CSS!=="undefined"&&typeof CSS.supports==="function"&&CSS.supports("height","100dvh")?"dvh":"vh",_agNoCqh=typeof window!=="undefined"&&typeof window.__AG_SDK_INT__==="number"&&window.__AG_SDK_INT__>0&&window.__AG_SDK_INT__<=30||typeof CSS==="undefined"||typeof CSS.supports!=="function"||!CSS.supports("height","100cqh"),_agCU=_agNoCqh?`1${_agDU}`.slice(1):"cqh",_agHasSup=typeof CSS!=="undefined"&&typeof CSS.supports==="function"&&CSS.supports("selector(:has(*))"),xa;',
        "top_level_agDU_viewport_unit",
    )

    # 1a. mad() system theme resolver via window.Android.getTheme()
    content = must_replace(
        content,
        'function mad(){return typeof window!=="undefined"&&window.matchMedia?window.matchMedia("(prefers-color-scheme: dark)").matches:!1}',
        'function mad(){try{if(typeof window!=="undefined"&&window.Android&&typeof window.Android.getTheme==="function"){var _t=window.Android.getTheme();if(_t==="dark")return!0;if(_t==="light")return!1}if(typeof window!=="undefined"&&window.__AG_RESOLVED_THEME__){if(window.__AG_RESOLVED_THEME__==="dark")return!0;if(window.__AG_RESOLVED_THEME__==="light")return!1}}catch(_e){}return typeof window!=="undefined"&&window.matchMedia?window.matchMedia("(prefers-color-scheme: dark)").matches:!1}',
        "mad_system_theme",
    )

    # 1b. B6e(a) hostTheme=system resolver + unconditional startup call
    content = must_replace(
        content,
        'function B6e(a){if(typeof window!=="undefined"){var b=(new URLSearchParams(window.location.search)).get("hostTheme");b!=="dark"&&b!=="light"||Mi.setState(b);',
        'function B6e(a){if(typeof window!=="undefined"){var b=(new URLSearchParams(window.location.search)).get("hostTheme");b==="system"&&(b=typeof window!=="undefined"&&window.Android&&window.Android.getTheme?window.Android.getTheme():(typeof window!=="undefined"?window.__AG_RESOLVED_THEME__:void 0));b!=="dark"&&b!=="light"||Mi.setState(b);',
        "B6e_hostTheme",
    )
    content = must_replace(
        content,
        "f&&B6e(g?.router);",
        "B6e(g?.router);",
        "B6e_startup_call",
    )

    # 1c. Theme sync (window.Android.setTheme, __agOnSystemThemeChanged, setThemeByUser)
    content = must_replace(
        content,
        'B=G=>{m.setState(G);G=q_({hostTheme:b?Mi.getState():void 0,themeMode:G});var H=v.getState();H=G===2?H.light:H.dark;var M=r_(G);D=!0;try{z$c(M,H,G,b)}finally{D=!1}l.setState(M);z(M)}',
        'B=G=>{m.setState(G);var _origG=G;G=q_({hostTheme:b?Mi.getState():void 0,themeMode:G});var H=v.getState();H=G===2?H.light:H.dark;var M=r_(G);D=!0;try{z$c(M,H,G,b)}finally{D=!1}l.setState(M);try{var _m=M.uiTheme==="vs-dark"?"dark":"light",_thm=b||_origG!==1?_m:"system";window.__agSelectedTheme=_thm;window.Android&&window.Android.setTheme&&window.Android.setTheme(_thm)}catch(_e){}z(M)}',
        "theme_setTheme",
    )
    content = must_replace(
        content,
        ':window.matchMedia("(prefers-color-scheme: dark)").addEventListener("change",\n()=>{m.getState()===1&&B(1)});',
        ':(c=()=>{if(c._updating)return;c._updating=!0;try{var _cur=window.Android&&window.Android.getTheme?window.Android.getTheme():window.__AG_RESOLVED_THEME__;if((_cur==="dark"||_cur==="light")&&Mi.getState()!==_cur)Mi.setState(_cur)}catch(_e){}try{m.getState()===1&&B(1)}catch(_e){}try{typeof window!=="undefined"&&window.dispatchEvent(typeof CustomEvent==="function"?new CustomEvent("__ag_theme_change"):new Event("__ag_theme_change"))}catch(_e){}c._updating=!1},c._updating=!1,window.__agOnSystemThemeChanged=c,Mi.onDidChange(()=>{c._updating||c()}),window.matchMedia&&window.matchMedia("(prefers-color-scheme: dark)").addEventListener("change",c));',
        "theme_system_listener",
    )
    content = must_replace(
        content,
        "pushUpdate:G=>{switch(G){case 2:G=2;break;case 3:G=1;break;case 1:G=3;break;default:G=1}q6e(a,G)}",
        'pushUpdate:G=>{var _orig=G;switch(G){case 2:G=2;break;case 3:G=1;break;case 1:G=3;break;default:G=1}q6e(a,G);B(_orig);try{var _um=_orig===2?"light":(_orig===3?"dark":"system");window.Android&&window.Android.setThemeByUser&&window.Android.setThemeByUser(_um)}catch(_e){}}',
        "theme_pushUpdate",
    )

    # 2. AuxPane v2 redesign + Overview popover button (Gqe) on Mobile & Desktop + Local Iframe Preview (YEc, #36)
    content = must_replace(
        content,
        'auxPaneComponent:{feature:{overviewPanelMode:"outputs"}}',
        'auxPaneComponent:{feature:{overviewPanelMode:"full",redesignEnabled:!0}}',
        "auxPane_outputs_to_full",
    )
    content = must_replace(
        content,
        'I.createElement(Tre,{cascadeId:a}),r!==void 0&&(r.kind!=="customView"||t.length>0)&&I.createElement(HZ,{iconName:"dock_to_bottom",onClick:()=>{z()},"aria-label":H,dataTestId:"mobile-toggle-aux-sidebar",size:"icon-touch",showAttentionDot:q})',
        'I.createElement(Tre,{cascadeId:a}),I.createElement(Gqe,null),r!==void 0&&(r.kind!=="customView"||t.length>0)&&I.createElement(HZ,{iconName:"dock_to_bottom",onClick:()=>{z()},"aria-label":H,dataTestId:"mobile-toggle-aux-sidebar",size:"icon-touch",showAttentionDot:q})',
        "mobile_header_Gqe",
    )
    content = must_replace(
        content,
        'u=q?I.createElement(bIe,{content:V,sidePanel:Y}):I.createElement(VIe,',
        'u=q?I.createElement(bIe,{content:F,sidePanel:Y}):I.createElement(VIe,',
        "mobile_bIe_with_overview_host",
    )
    content = must_replace(
        content,
        'return I.createElement(eHe,\n{cascadeId:m,presentation:B,enabled:!q&&(n||p)},',
        'return I.createElement(eHe,\n{cascadeId:m,presentation:B,enabled:n||p},',
        "mobile_eHe_overview_detection",
    )
    content = must_replace(
        content,
        'function bne(a,b){a=b??a;',
        'function bne(a,b){a=a??b;',
        "bne_keep_open_when_count_positive",
    )
    content = must_replace(
        content,
        '{id:"modifiedFiles",get title(){return S3("modifiedFiles")},defaultEnabled:!1}',
        '{id:"modifiedFiles",get title(){return S3("modifiedFiles")},defaultEnabled:!0}',
        "enable_modifiedFiles_by_default",
    )
    content = must_replace(
        content,
        '{type:"fileView",id:"open-file",get title(){return chrome.i18n.getMessage("8000827999079388906")},\nicon:I.createElement(dy,{name:"draft",size:16}),veKey:"v31",onSelect:({logEvent:a,commandsService:b,openSidePanelTab:c,panelScope:d,getOpenFileNewTabAction:f})=>{a("aux_new_tab_open_file_click");f()==="emptyFileTab"?c({type:"fileView",fileView:{}},void 0,{panelScope:d,keepOpen:!0,source:"new_tab_card"}):b?.executeCommand("openCommandPalette")}}',
        '{type:"fileView",id:"open-file",get title(){return chrome.i18n.getMessage("8000827999079388906")},\nicon:I.createElement(dy,{name:"draft",size:16}),veKey:"v31",onSelect:({logEvent:a,openSidePanelTab:c,panelScope:d})=>{a("aux_new_tab_open_file_click");c({type:"fileView",fileView:{}},void 0,{panelScope:d,keepOpen:!0,source:"new_tab_card"})}}',
        "open_file_card",
    )
    content = must_replace(
        content,
        'fileExplorerTab:{feature:{isEnabled:!1},',
        'fileExplorerTab:{feature:{isEnabled:!0},',
        "fileExplorerTab_main",
    )
    content = must_replace(
        content,
        'browserAuxPane:{feature:!1,\napplyAll:[{runtimeGating:{host:[ej.Web.Desktop,ej.Web.Mobile],userCohort:["google"]},feature:YEc},',
        'browserAuxPane:{feature:!1,\napplyAll:[{runtimeGating:{host:[ej.Web.Desktop,ej.Web.Mobile]},feature:YEc},',
        "browserAuxPane_iframe_preview_remote",
    )
    content = must_replace(
        content,
        'browserAuxPane:{feature:!1,applyAll:[{runtimeGating:{host:[ej.Web.Desktop,ej.Web.Mobile],userCohort:["google"]},feature:YEc},',
        'browserAuxPane:{feature:!1,applyAll:[{runtimeGating:{host:[ej.Web.Desktop,ej.Web.Mobile]},feature:YEc},',
        "browserAuxPane_iframe_preview_main",
    )

    # 3. Enable Plugins/Marketplace V3 (with Custom Marketplaces) & Automations and wire them inside Settings
    content = must_replace(
        content,
        'plugins:{feature:!1,applyAll:[{runtimeGating:{customFlag:"enable-plugins"},feature:!0}]}',
        'plugins:{feature:!0,applyAll:[{runtimeGating:{customFlag:"enable-plugins"},feature:!0}]}',
        "plugins_feature",
    )
    content = must_replace(
        content,
        'y=Gi(b.getExperimentEnabledProvider("enable-sidecars"),D=>l&&(m||D));',
        'y=Ji(!0);',
        "extensibility_y",
    )
    content = must_replace(
        content,
        'showUISidecars:b.getExperimentEnabledProvider("enable-ui-sidecars"),showDeclaredPermissions:b.getExperimentEnabledProvider("jetski-sidecar-declared-permissions"),',
        'showUISidecars:Ji(!0),showDeclaredPermissions:b.getExperimentEnabledProvider("jetski-sidecar-declared-permissions"),',
        "extensibility_flags",
    )
    content = must_replace(
        content,
        'deletePlugin:async z=>n(async B=>{var D=Cc(lia);D.pluginId=z.pluginId;return B.deletePlugin(D)}),listPluginAuthProviders:async z=>\nn(B=>B.listPluginAuthProviders(Cc(mia,z??{}))),',
        'deletePlugin:async z=>{try{var _dr=await n(async B=>{var D=Cc(lia);D.pluginId=z.pluginId;return B.deletePlugin(D)});if(_dr&&_dr.success!==!1)return _dr}catch(_e){}try{if(window.Android&&window.Android.uninstallMarketplacePlugin&&window.Android.uninstallMarketplacePlugin(z.pluginId)){await new Promise(r=>setTimeout(r,250));return{success:!0,message:""}}}catch(_e2){}return{success:!1,message:"Failed to delete plugin"}},listPluginAuthProviders:async z=>{try{return await n(B=>B.listPluginAuthProviders(Cc(mia,z??{})))}catch(_e){return{providers:[]}}},',
        "deletePlugin_and_authProviders_fallback",
    )
    content = must_replace(
        content,
        'searchMarketplace:async z=>n(B=>B.searchMarketplace(Cc(yia,{query:z.query??"",groupId:z.groupId??"",pageToken:z.pageToken??"",marketplace:z.marketplace??""}))),listCustomMarketplaces:async()=>n(z=>z.listCustomMarketplaces(Cc(Aia,{}))),addCustomMarketplace:async z=>n(B=>B.addCustomMarketplace(Cc(Bia,{source:z.source,gitRef:z.gitRef??"",sparsePaths:z.sparsePaths??[],autoSync:z.autoSync??!1,validateOnly:z.validateOnly??!1}))),syncCustomMarketplace:async z=>n(B=>B.syncCustomMarketplace(Cc(Cia,{name:z.name}))),\nremoveCustomMarketplace:async z=>n(B=>B.removeCustomMarketplace(Cc(Dia,{name:z.name}))),getMarketplaceCustomization:async z=>n(B=>B.getMarketplaceCustomization(Cc(Jia,{id:z.id,includePreview:z.includePreview??!1}))),getMarketplaceBundles:async z=>n(B=>B.getMarketplaceBundles(Cc(xia,{ids:z.ids??[]}))),getMarketplaceFeatured:async()=>n(z=>z.getMarketplaceFeatured(Cc(zia,{}))),getOnboardingPersonas:async()=>n(z=>z.getOnboardingPersonas(Cc(Eia,{}))),detectExternalAgentMigrations:async()=>n(z=>z.detectExternalAgentMigrations(Cc(Fia,\n{}))),importExternalAgentMigrations:async z=>n(B=>B.importExternalAgentMigrations(Cc(Gia,{selectedItemIds:z.selectedItemIds,selectedSessionIds:z.selectedSessionIds}))),getMarketplacePluginUpdates:async z=>n(B=>B.getMarketplacePluginUpdates(Cc(Hia,{}),z?.signal?{signal:z.signal}:void 0)),dismissMarketplacePluginUpdates:async z=>n(B=>B.dismissMarketplacePluginUpdates(Cc(Iia,{ids:z?.ids??[]}))),installCustomization:async z=>n(B=>B.installCustomization(Cc(Kia,{id:z.id,bundleId:z.bundleId,isUpgrade:z.isUpgrade,\nexcludedMemberIds:z.excludedMemberIds??[]}))),',
        NEW_MP_BLOCK_V3,
        "marketplace_rpcs_v3",
    )
    content = must_replace(
        content,
        'function XX(a,b){return b.find(c=>GUc(c.installedFrom,a))}',
        'function XX(a,b){return b.find(c=>GUc(c.installedFrom,a)||(a?.id&&VX(c)===a.id.split("/").pop()))}',
        "XX_match_by_dir_fallback",
    )
    content = must_replace(
        content,
        '["App",{sections:[{get title(){return chrome.i18n.getMessage("5555152928001011405")},\nsettings:[ij.KEEP_COMPUTER_AWAKE,ij.RUN_IN_BACKGROUND,ij.AUTO_CHECK_FOR_UPDATES]}]}]]);',
        '["App",{sections:[{get title(){return chrome.i18n.getMessage("5555152928001011405")},\nsettings:[ij.KEEP_COMPUTER_AWAKE,ij.RUN_IN_BACKGROUND,ij.AUTO_CHECK_FOR_UPDATES]}]}],["Automations",{sections:[]}]]);',
        "Edc_automations_screen",
    )
    content = must_replace(
        content,
        '{screen:"Customizations",section:"agent"},\n{screen:"Environments",section:"system"}',
        '{screen:"Customizations",section:"agent"},{screen:"Automations",section:"agent"},\n{screen:"Environments",section:"system"}',
        "settings_nav_screens",
    )
    content = must_replace(
        content,
        'case "Customizations":return"extension";case "Environments":',
        'case "Customizations":return"extension";case "Automations":return"schedule";case "Environments":',
        "settings_nav_automations_icon",
    )
    content = must_replace(
        content,
        'if(!a)return Edc;var b=new Map(Edc);b.delete("Customizations");return b',
        'return Edc',
        "Edc_keep_customizations",
    )
    content = must_replace(
        content,
        'a.get("plugins")&&(n=n.filter(p=>p!=="Customizations"));return n',
        'return n',
        "keep_customizations_in_settings",
    )
    content = must_replace(
        content,
        'var $Xc=()=>{var {authorities:a,selectedAuthority:b,setSelectedAuthority:c,selectedGeminiDir:d,selectedConfigDir:f}=jY(),g=wk().get("projectsCustomizations")?.showHeadCustomizationsInMainScreen??!1,h=(0,I.useMemo)(()=>g?["file:///google/src/files/head/depot/"]:[],[g]);return a.length===0?(h=chrome.i18n.getMessage("5604820754051038624"),I.createElement(OW,{title:chrome.i18n.getMessage("559517386420690998")},I.createElement("div",{className:"flex items-center gap-2 text-muted-foreground"},I.createElement(qF,\n{size:14,className:"text-muted-foreground"}),h))):I.createElement(ZXc,{key:b,geminiDir:d,configDir:f,workspaceUris:h,tabs:a.map(k=>({id:k.authority,label:k.displayName})),selectedAuthority:b,onSelectAuthority:c})}',
        'var $Xc=()=>I.createElement(u7c,null,I.createElement(yBe,null,I.createElement(Pie,null,I.createElement(qme,{embedded:!0}))))',
        "$Xc_replace_with_marketplace_qme",
    )
    content = must_replace(
        content,
        'case "Customizations":return I.createElement($Xc,null);',
        'case "Customizations":return I.createElement($Xc,null);case "Automations":return I.createElement(tLe,null);',
        "mobile_automations_screen",
    )
    content = must_replace(
        content,
        'I.createElement("div",{style:{display:d==="Customizations"?\n"block":"none"}},I.createElement($Xc,null))',
        'I.createElement("div",{style:{display:d==="Customizations"?\n"block":"none"}},I.createElement($Xc,null)),I.createElement("div",{style:{display:d==="Automations"?"block":"none",paddingRight:"2.5rem"}},I.createElement(tLe,null))',
        "desktop_settings_automations_screen",
    )
    content = must_replace(
        content,
        'c({to:"/",replace:h?.replace,search:k=>{k={...k};delete k.cascadeId;delete k.focused;',
        'c({to:"/",replace:h?.replace,search:k=>{k={...k};delete k.cascadeId;delete k.focused;delete k.settingsOpen;delete k.settingsScreen;delete k.settingsProjectId;delete k.settingsSection;delete k.settingsLocationId;',
        "close_settings_on_home_nav",
    )

    # Dual-mode Kle / pme / qme inside Settings modal and on /customizations route
    old_Kle = (
        'function Kle({tab:a,onSelect:b,disabledReasons:c={}}){var d=I.useId(),f=chrome.i18n.getMessage("4017027107572436279");return I.createElement("nav",{"aria-label":f,className:"agy-pill inline-flex items-center h-8 rounded-lg border border-border bg-secondary/20 p-0.5 gap-0.5 select-none","data-testid":"plugins-tabs"},Jle.map(({tab:g,to:h})=>{a:{switch(g){case "browse":var k=chrome.i18n.getMessage("1190329632184314695");break a;case "installed":k=chrome.i18n.getMessage("6881474493510589049");break a}k=\n'
        'void 0}var l=g===a,m=c[g];return m!==void 0?(h=`${d}-${g}`,I.createElement(I.Fragment,{key:g},I.createElement("button",{type:"button","aria-disabled":"true","aria-label":`${k}, ${m}`,"data-tooltip-id":h,className:sj("agy-pill inline-flex items-center justify-center h-full px-2 rounded-md shrink-0 whitespace-nowrap no-underline transition-colors cursor-pointer outline-none focus-visible:ring-1 focus-visible:ring-primary","text-secondary-foreground","opacity-50 !cursor-not-allowed"),"data-testid":`plugins-tab-${g}`},\n'
        'k),I.createElement(VI,{id:h,place:"bottom"},m))):I.createElement(x1,{key:g,to:h,activeOptions:{exact:!0},"aria-current":l?"page":void 0,onClick:()=>{l||b(g)},className:sj("agy-pill inline-flex items-center justify-center h-full px-2 rounded-md shrink-0 whitespace-nowrap no-underline transition-colors cursor-pointer outline-none focus-visible:ring-1 focus-visible:ring-primary",l?"bg-secondary text-foreground":"text-secondary-foreground hover:text-foreground"),"data-testid":`plugins-tab-${g}`},k)}))}'
    )
    new_Kle = (
        'function Kle({tab:a,onSelect:b,disabledReasons:c={},inRoute:inR=!0}){var d=I.useId(),f=chrome.i18n.getMessage("4017027107572436279");return I.createElement("nav",{"aria-label":f,className:"agy-pill inline-flex items-center h-8 rounded-lg border border-border bg-secondary/20 p-0.5 gap-0.5 select-none","data-testid":"plugins-tabs"},Jle.map(({tab:g,to:h})=>{var k=g==="browse"?chrome.i18n.getMessage("1190329632184314695"):g==="installed"?chrome.i18n.getMessage("6881474493510589049"):void 0,l=g===a,m=c[g];if(m!==void 0){h=`${d}-${g}`;return I.createElement(I.Fragment,{key:g},I.createElement("button",{type:"button","aria-disabled":"true","aria-label":`${k}, ${m}`,"data-tooltip-id":h,className:sj("agy-pill inline-flex items-center justify-center h-full px-2 rounded-md shrink-0 whitespace-nowrap no-underline transition-colors cursor-pointer outline-none focus-visible:ring-1 focus-visible:ring-primary","text-secondary-foreground","opacity-50 !cursor-not-allowed"),"data-testid":`plugins-tab-${g}`},k),I.createElement(VI,{id:h,place:"bottom"},m))}var cls=sj("agy-pill inline-flex items-center justify-center h-full px-2 rounded-md shrink-0 whitespace-nowrap no-underline transition-colors cursor-pointer outline-none focus-visible:ring-1 focus-visible:ring-primary",l?"bg-secondary text-foreground":"text-secondary-foreground hover:text-foreground");return inR?I.createElement(x1,{key:g,to:h,activeOptions:{exact:!0},"aria-current":l?"page":void 0,onClick:()=>{l||b(g)},className:cls,"data-testid":`plugins-tab-${g}`},k):I.createElement("button",{key:g,type:"button","aria-current":l?"page":void 0,onClick:()=>{l||b(g)},className:sj(cls,"border-none bg-transparent"),"data-testid":`plugins-tab-${g}`},k)}))}'
    )
    content = must_replace(content, old_Kle, new_Kle, "Kle_dual_mode")

    old_pme_qme = (
        'function pme(a){var b=a.MarkdownRenderer,c=a.scroller,d=a.tabsHost;a=a.searchHost;var {q:f}=Kn({strict:!1}),g=yn({select:X=>X.location.pathname}),h=wk().get("customizations"),{marketplace:k,createDisabledReason:l}=aId(),{marketplaceDisabled:m}=oM(),n=h?.showPluginUpdates??!1,p=k.kind!=="open"||g.startsWith("/customizations/installed")?"installed":"browse";g=h?.pluginSources??"local";var q=z_(),r=g==="remote",[t,u]=(0,I.useState)(()=>f??q.searchQuery),[v,x]=(0,I.useState)(f);v!==f&&(x(f),f!==void 0&&\n'
        'u(f));(0,I.useEffect)(()=>{q.searchQuery=t},[q,t]);g=(h?.rankedMarketplace??!1)&&!r;var [y,A]=(0,I.useState)(()=>q.marketplaceCategory);(0,I.useEffect)(()=>{q.marketplaceCategory=y},[q,y]);var C=BE();C=lme({enabled:!!h?.enableAddMarketplace&&H3(h).showPlugins&&!m&&k.kind==="open"&&!r&&!Nj(h)&&!C});var [z,B]=(0,I.useState)(()=>q.marketplaceScope);(0,I.useEffect)(()=>{q.marketplaceScope=z},[q,z]);z&&z!=="default"&&C.available&&!C.isLoading&&!C.marketplaces.some(X=>X.name===z)&&B("");var D=(0,I.useCallback)(X=>\n'
        '{B(X);A(null);c.current&&(c.current.scrollTop=0)},[c]),E=C.available?z:"",F=z!==""&&!C.settled,G=Gle(E,C.marketplaces),H=E!==""&&E!=="default",M=C.marketplaces.length>0||!C.settled||C.error!==null,K=g&&!H?y?.id??"":"";h=h?.showHeaderAddMenu??!1;var L=wke({skills:mme,workspaceUris:nme,refetch:ome}),O=(0,I.useCallback)(X=>{A(X);c.current&&(c.current.scrollTop=0)},[c]);H=g&&p==="browse"&&!H;var P=chrome.i18n.getMessage("2076400007832484872"),Q=chrome.i18n.getMessage("2168145359142833715");P=I.createElement(tle,\n'
        '{searchQuery:t,onSearchQueryChange:u,placeholder:Q,inputTestId:"customizations-search",chips:H&&y?[{id:"category",label:y.label,removeLabel:P,onRemove:()=>{O(null)},testId:"marketplace-category-chip"}]:[],onInputClick:()=>{},onClearClick:()=>{}});var {logTabToggle:R,logSearch:S}=E1(),T=NHd(t,800),U=(0,I.useRef)(t),V=(0,I.useRef)("");(0,I.useEffect)(()=>{M&&(V.current=t)},[M,t]);(0,I.useEffect)(()=>{r||T===U.current||(U.current=T)&&!M&&T!==V.current&&S(p,T)},[T,p,r,M,S]);return I.createElement(kme,\n'
        '{searchQuery:r?"":t,category:K,onSelectCategory:g?O:void 0,rankedMarketplace:g,enabled:!m&&k.kind!=="hidden"&&!G&&!F,pending:!m&&F,marketplace:E},(!r&&n||k.kind!=="hidden")&&(0,Dn.createPortal)(I.createElement(I.Fragment,null,!r&&n&&I.createElement(eme,{enabled:!m}),C.available&&p==="browse"&&I.createElement(Ele,{customMarketplaces:C,scope:E,onScopeChange:D}),k.kind!=="hidden"&&I.createElement(Kle,{tab:p,onSelect:R,disabledReasons:k.kind==="disabled"?{browse:k.reason}:void 0})),d),(0,Dn.createPortal)(I.createElement("div",\n'
        '{className:"flex items-center gap-2"},I.createElement("div",{className:"min-w-0 flex-1"},P),H&&I.createElement(Lle,{category:y,onCategoryChange:O}),h&&I.createElement(Ile,{createDisabledReason:l,onAddSkill:L.startPick,isSkillUploadBusy:L.isBusy})),a),h&&L.error&&I.createElement("div",{className:"mb-4"},I.createElement(t1,{error:L.error,onDismiss:L.clearError})),I.createElement(UHd,{value:t},r?I.createElement(hme,{tab:p,MarkdownRenderer:b}):p==="browse"&&G?I.createElement(Fle,{marketplace:G}):I.createElement(Bn,\n'
        'null)),h&&I.createElement(hke,{isOpen:!!L.pendingReplaceSkillId,skillId:L.pendingReplaceSkillId,onClose:L.cancelReplace,onConfirm:L.confirmReplace}))}\n'
        'function qme({MarkdownRenderer:a}={}){F3("v126");var b=yn({select:u=>Xl(u).customizationsLocationId}),{isScoped:c,requested:d,unavailable:f,pending:g}=Yie(b),h=eje(),k=!h&&c?d:void 0,l=chrome.i18n.getMessage("3243046395312326102"),m=chrome.i18n.getMessage("424943545922336388",[k?.label??""]),n=(0,I.useRef)(null);(0,I.useLayoutEffect)(()=>{n.current&&n.current.scrollTop!==0&&(n.current.scrollTop=0)},[b]);var [p,q]=(0,I.useState)(null),[r,t]=(0,I.useState)(null);return I.createElement("div",{className:"flex-1 flex flex-col overflow-hidden h-full min-h-0 bg-background"},\n'
        'I.createElement("div",{ref:n,className:"flex-1 overflow-y-auto min-h-0 [scrollbar-gutter:stable]"},I.createElement("div",{className:"sticky top-0 z-20 bg-background"},I.createElement("div",{className:"w-full max-w-4xl mx-auto px-4 sm:px-8 pt-8 pb-4 flex flex-col gap-4"},I.createElement("div",{className:"flex flex-wrap items-center justify-between gap-2 sm:gap-4"},I.createElement("h1",{className:"text-xl font-medium text-foreground select-none sm:px-3 m-0"},k?m:l),I.createElement("div",{className:h?\n'
        '"flex flex-wrap items-center gap-2 sm:gap-3":"flex items-center gap-2.5"},I.createElement("div",{ref:q,className:"contents"}),h&&I.createElement(fje,{locationId:b}))),I.createElement("div",{ref:t,className:"contents"}))),I.createElement("div",{className:"w-full max-w-4xl mx-auto px-4 sm:px-8 pt-2 pb-6"},f?I.createElement(gje,{location:d,locationId:b,pending:g}):p&&r&&I.createElement(tqb,{locationId:b},I.createElement(pme,{MarkdownRenderer:a,scroller:n,tabsHost:p,searchHost:r})))))};'
    )
    new_pme_qme = (
        'function pme(a){var b=a.MarkdownRenderer||X1,c=a.scroller,d=a.tabsHost,emb=!!a.embedded;a=a.searchHost;var {q:f}=Kn({strict:!1}),g=yn({select:X=>X.location.pathname}),pMid=I.useContext(Gza),inR=!emb&&pMid!==void 0&&g.startsWith("/customizations"),[locTab,setLocTab]=(0,I.useState)("browse"),[det,setDet]=(0,I.useState)(null),h=wk().get("customizations"),{marketplace:k,createDisabledReason:l}=aId(),{marketplaceDisabled:m}=oM(),n=h?.showPluginUpdates??!1,p=k.kind!=="open"?"installed":inR?(g.startsWith("/customizations/installed")?"installed":"browse"):locTab;g=h?.pluginSources??"local";var q=z_(),r=g==="remote",[t,u]=(0,I.useState)(()=>f??q.searchQuery),[v,x]=(0,I.useState)(f);v!==f&&(x(f),f!==void 0&&u(f));(0,I.useEffect)(()=>{q.searchQuery=t},[q,t]);'
        '(0,I.useEffect)(()=>{if(!inR){window.__agCustSelect=setDet;window.__agCustTab=setLocTab;return()=>{if(window.__agCustSelect===setDet)window.__agCustSelect=null;if(window.__agCustTab===setLocTab)window.__agCustTab=null}}},[inR]);'
        'g=(h?.rankedMarketplace??!1)&&!r;var [y,A]=(0,I.useState)(()=>q.marketplaceCategory);(0,I.useEffect)(()=>{q.marketplaceCategory=y},[q,y]);var C=BE();C=lme({enabled:!!h?.enableAddMarketplace&&H3(h).showPlugins&&!m&&k.kind==="open"&&!r&&!Nj(h)&&!C});var [z,B]=(0,I.useState)(()=>q.marketplaceScope);(0,I.useEffect)(()=>{q.marketplaceScope=z},[q,z]);z&&z!=="default"&&C.available&&!C.isLoading&&!C.marketplaces.some(X=>X.name===z)&&B("");var D=(0,I.useCallback)(X=>{B(X);A(null);c.current&&(c.current.scrollTop=0)},[c]),E=C.available?z:"",F=z!==""&&!C.settled,G=Gle(E,C.marketplaces),H=E!==""&&E!=="default",M=C.marketplaces.length>0||!C.settled||C.error!==null,K=g&&!H?y?.id??"":"";h=h?.showHeaderAddMenu??!1;var L=wke({skills:mme,workspaceUris:nme,refetch:ome}),O=(0,I.useCallback)(X=>{A(X);c.current&&(c.current.scrollTop=0)},[c]);H=g&&p==="browse"&&!H;var P=chrome.i18n.getMessage("2076400007832484872"),Q=chrome.i18n.getMessage("2168145359142833715");P=I.createElement(tle,{searchQuery:t,onSearchQueryChange:u,placeholder:Q,inputTestId:"customizations-search",chips:H&&y?[{id:"category",label:y.label,removeLabel:P,onRemove:()=>{O(null)},testId:"marketplace-category-chip"}]:[],onInputClick:()=>{},onClearClick:()=>{}});var {logTabToggle:R,logSearch:S}=E1(),T=NHd(t,800),U=(0,I.useRef)(t),V=(0,I.useRef)("");(0,I.useEffect)(()=>{M&&(V.current=t)},[M,t]);(0,I.useEffect)(()=>{r||T===U.current||(U.current=T)&&!M&&T!==V.current&&S(p,T)},[T,p,r,M,S]);var onTab=tb=>{inR||setLocTab(tb);setDet(null);R(tb)};'
        'if(!inR&&det)return I.createElement("div",null,I.createElement("button",{type:"button",onClick:()=>setDet(null),className:"mb-4 inline-flex items-center gap-1 text-sm text-muted-foreground hover:text-foreground bg-transparent border-none cursor-pointer p-0"},I.createElement(dy,{name:"arrow_back",size:16}),chrome.i18n.getMessage("3243046395312326102")),det.bundleId?I.createElement(Qie,{bundleId:det.bundleId}):I.createElement(iId,{key:`${det.installDir??""}:${det.catalogId??""}`,installDir:det.installDir,catalogId:det.catalogId,onClose:()=>setDet(null),onUninstalled:()=>setDet(null),onDisconnected:()=>setDet(null),MarkdownRenderer:b}));'
        'return I.createElement(kme,{searchQuery:r?"":p==="browse"?t:"",category:K,onSelectCategory:g?O:void 0,rankedMarketplace:g,enabled:!m&&k.kind!=="hidden"&&!G&&!F,pending:!m&&F,marketplace:E},(!r&&n||k.kind!=="hidden")&&(0,Dn.createPortal)(I.createElement(I.Fragment,null,!r&&n&&I.createElement(eme,{enabled:!m}),C.available&&p==="browse"&&I.createElement(Ele,{customMarketplaces:C,scope:E,onScopeChange:D}),k.kind!=="hidden"&&I.createElement(Kle,{tab:p,onSelect:onTab,disabledReasons:k.kind==="disabled"?{browse:k.reason}:void 0,inRoute:inR})),d),(0,Dn.createPortal)(I.createElement("div",{className:"flex items-center gap-2"},I.createElement("div",{className:"min-w-0 flex-1"},P),H&&I.createElement(Lle,{category:y,onCategoryChange:O}),h&&I.createElement(Ile,{createDisabledReason:l,onAddSkill:L.startPick,isSkillUploadBusy:L.isBusy})),a),h&&L.error&&I.createElement("div",{className:"mb-4"},I.createElement(t1,{error:L.error,onDismiss:L.clearError})),I.createElement(UHd,{value:t},r?I.createElement(hme,{tab:p,MarkdownRenderer:b}):p==="browse"&&G?I.createElement(Fle,{marketplace:G}):inR?I.createElement(Bn,null):(p==="browse"?I.createElement(qle,{MarkdownRenderer:b}):I.createElement(Zke,{MarkdownRenderer:b}))),h&&I.createElement(hke,{isOpen:!!L.pendingReplaceSkillId,skillId:L.pendingReplaceSkillId,onClose:L.cancelReplace,onConfirm:L.confirmReplace}))}\n'
        'function qme({MarkdownRenderer:a,embedded:emb=!1}={}){F3("v126");var b=yn({select:u=>Xl(u).customizationsLocationId}),{isScoped:c,requested:d,unavailable:f,pending:g}=Yie(b),h=eje(),k=!h&&c?d:void 0,l=chrome.i18n.getMessage("3243046395312326102"),m=chrome.i18n.getMessage("424943545922336388",[k?.label??""]),n=(0,I.useRef)(null);(0,I.useLayoutEffect)(()=>{n.current&&n.current.scrollTop!==0&&(n.current.scrollTop=0)},[b]);var [p,q]=(0,I.useState)(null),[r,t]=(0,I.useState)(null);return I.createElement("div",{"data-agy-embedded-cust":emb?"1":void 0,className:"flex-1 flex flex-col overflow-hidden h-full min-h-0 bg-background"},I.createElement("div",{ref:n,className:"flex-1 overflow-y-auto min-h-0 [scrollbar-gutter:stable]"},I.createElement("div",{className:"sticky top-0 z-20 bg-background"},I.createElement("div",{className:"w-full max-w-4xl mx-auto px-4 sm:px-8 pt-6 pb-4 flex flex-col gap-4"},I.createElement("div",{className:"flex flex-wrap items-center justify-between gap-2 sm:gap-4",style:emb?{paddingRight:"2.75rem"}:void 0},I.createElement("h1",{className:"text-xl font-medium text-foreground select-none sm:px-3 m-0"},k?m:l),I.createElement("div",{className:h?"flex flex-wrap items-center gap-2 sm:gap-3":"flex items-center gap-2.5"},I.createElement("div",{ref:q,className:"contents"}),h&&I.createElement(fje,{locationId:b}))),I.createElement("div",{ref:t,className:"contents"}))),I.createElement("div",{className:"w-full max-w-4xl mx-auto px-4 sm:px-8 pt-2 pb-6"},f?I.createElement(gje,{location:d,locationId:b,pending:g}):p&&r&&I.createElement(tqb,{locationId:b},I.createElement(pme,{MarkdownRenderer:a,scroller:n,tabsHost:p,searchHost:r,embedded:emb})))))};'
    )
    content = must_replace(content, old_pme_qme, new_pme_qme, "pme_qme_dual_mode")

    content = must_replace(
        content,
        'h=Ml(B=>B.newConvoResourceSelector.selectedEnvironmentByProject),k=d.get("currentWorkspace")?.workspaceUri??void 0,l=a||b?.project?.id;a=(0,I.useMemo)(()=>l?f.getProjectStateProvider(l):void 0,[l,f]);a=Pl(a);var m=l?h[l]:void 0',
        'h=Ml(B=>B.newConvoResourceSelector?.selectedEnvironmentByProject),k=d.get("currentWorkspace")?.workspaceUri??void 0,l=a||b?.project?.id;a=(0,I.useMemo)(()=>l?f.getProjectStateProvider(l):void 0,[l,f]);a=Pl(a);var m=l&&h?h[l]:void 0',
        "safe_redux_selectedEnvironmentByProject",
    )

    content = must_replace(
        content,
        'return yn({select:c=>{c=c.matches.find(d=>a.from?a.from===d.routeId:d.id===b);An(!((a.shouldThrow??!0)&&!c),`Could not find ${a.from?`an active match from "${a.from}"`:"a nearest match!"}`);if(c!==void 0)return a.select?a.select(c):c},structuralSharing:a.structuralSharing})}',
        'return yn({select:c=>{c=c.matches.find(d=>a.from?a.from===d.routeId:d.id===b)||c.matches[c.matches.length-1]||{params:{},_strictParams:{},search:{},_strictSearch:{}};if(c!==void 0)return a.select?a.select(c):c},structuralSharing:a.structuralSharing})}',
        "route_match_fallback_outside_outlet",
    )

    content = must_replace(
        content,
        'I.createElement(x1,{to:d,params:f,search:g,onClick:m,"aria-label":p,"aria-describedby":z,className:"rounded-sm after:absolute after:inset-0 after:rounded-xl focus-visible:outline-none focus-visible:ring-1 focus-visible:ring-primary text-left"}',
        'I.createElement(x1,{to:d,params:f,search:g,onClick:ev=>{m?.(ev);if(typeof window!=="undefined"&&window.__agCustSelect&&ev?.currentTarget?.closest?.(\'[data-agy-embedded-cust]\')){ev.preventDefault();window.__agCustSelect({installDir:d==="/customizations/plugins/$pluginId"?f?.pluginId:void 0,catalogId:g?.id||(f?tL(f):void 0)})}},"aria-label":p,"aria-describedby":z,className:"rounded-sm after:absolute after:inset-0 after:rounded-xl focus-visible:outline-none focus-visible:ring-1 focus-visible:ring-primary text-left"}',
        "card_detail_in_settings",
    )

    content = must_replace(
        content,
        'I.createElement(x1,{to:"/customizations",search:c?{q:b}:void 0,className:l,"data-testid":"marketplace-invitation"},\nm)',
        'I.createElement(x1,{to:"/customizations",search:c?{q:b}:void 0,onClick:ev=>{if(typeof window!=="undefined"&&window.__agCustTab&&ev?.currentTarget?.closest?.(\'[data-agy-embedded-cust]\')){ev.preventDefault();window.__agCustTab("browse")}},className:l,"data-testid":"marketplace-invitation"},\nm)',
        "browse_in_settings",
    )

    content = must_replace(
        content,
        'var mY=()=>{var {getActiveEditor:a}=(0,I.useContext)(mP),{logEvent:b}=zL(),c=MU();return(0,I.useCallback)((d,f)=>{b("AGENT_MANAGER_HOME");c({project:d,clearProject:f?.clearProject});queueMicrotask(()=>{wz(a())})},[a,b,c])};',
        'var mY=()=>{var {getActiveEditor:a}=(0,I.useContext)(mP),{logEvent:b}=zL(),c=MU(),hideS=qAa();return(0,I.useCallback)((d,f)=>{hideS?.();b("AGENT_MANAGER_HOME");c({project:d,clearProject:f?.clearProject});queueMicrotask(()=>{wz(a())})},[a,b,c,hideS])};',
        "mY_close_settings_on_prompt",
    )

    content = must_replace(
        content,
        'var Ixc=()=>{var a=Hn(),b=xxc();return(0,I.useCallback)(c=>{var d=b();a({to:"/sidecars/$sidecarId",params:{sidecarId:c},...(d?{search:d}:{})})},[a,b])}',
        'var Ixc=()=>{var a=Hn(),b=xxc(),hideS=qAa();return(0,I.useCallback)(c=>{hideS?.();var d=b();a({to:"/sidecars/$sidecarId",params:{sidecarId:c},...(d?{search:d}:{})})},[a,b,hideS])}',
        "Ixc_close_settings",
    )

    content = must_replace(
        content,
        'Kxc=()=>{var a=Hn(),b=xxc();return(0,I.useCallback)(c=>{var d=b();a({to:"/sidecars/triggers/$triggerId",params:{triggerId:c},...(d?{search:d}:{})})},[a,b])}',
        'Kxc=()=>{var a=Hn(),b=xxc(),hideS=qAa();return(0,I.useCallback)(c=>{hideS?.();var d=b();a({to:"/sidecars/triggers/$triggerId",params:{triggerId:c},...(d?{search:d}:{})})},[a,b,hideS])}',
        "Kxc_close_settings",
    )

    content = must_replace(
        content,
        'l=b?Sea(typeof b==="string"?ng(b):b):"/";d=async n=>{',
        'l=b?Sea(typeof b==="string"?ng(b):b):"/sdcard";d=async n=>{',
        "default_sdcard_path",
    )

    # 4. Enable Voice Mode, Microphone, Permissions Selector, Orchestrator Model Selection, and touch/menu fixes
    content = must_replace(
        content,
        'inputComponent:{feature:{hideAgentSelectorIfEmpty:!1,hideInSubagentConversation:!1,showPermissionsSelector:!1,disableInlineCompletion:!0,\nshowInternalModesDropdown:!1,enableMicrophone:f,environmentSelector:a.composerEnvironmentSelector,composerHeader:a.composerHeader,permissionsSelector:a.composerPermissionsSelector,modelSelectorLock:a.modelSelectorLock,readOnlyConversation:a.readOnlyConversation,showModelUsage:!0,showModelSelectorUpgradePrompts:!1,enableFileSystemCategoriesInMentions:!1,enableGoogleWorkspaceMentions:!1,enableVoiceRelay:!1,enablePasteTextAsSnippet:!1,enableQueuedMessageReordering:!1,enableHelpCommand:!1',
        'inputComponent:{feature:{hideAgentSelectorIfEmpty:!1,hideInSubagentConversation:!1,showPermissionsSelector:!0,disableInlineCompletion:!0,\nshowInternalModesDropdown:!1,enableMicrophone:!0,environmentSelector:a.composerEnvironmentSelector,composerHeader:a.composerHeader,permissionsSelector:a.composerPermissionsSelector,modelSelectorLock:a.modelSelectorLock,readOnlyConversation:a.readOnlyConversation,showModelUsage:!0,showModelSelectorUpgradePrompts:!1,enableFileSystemCategoriesInMentions:!1,enableGoogleWorkspaceMentions:!1,enableVoiceRelay:!0,enablePasteTextAsSnippet:!0,enableQueuedMessageReordering:!1,enableHelpCommand:!1',
        "inputComponent_full",
    )
    content = must_replace(
        content,
        '{runtimeGating:{host:[ej.Web.Mobile],customFlag:"enable-permissions-selector"},feature:{showPermissionsSelector:!0}}',
        '{runtimeGating:{customFlag:"enable-permissions-selector"},feature:{showPermissionsSelector:!0}}',
        "showPermissionsSelector_gating",
    )
    content = must_replace(
        content,
        'inputComponent:{feature:{disableInlineCompletion:!0,showInternalModesDropdown:!1,\nenableHelpCommand:!1,enableMicrophone:!1,enableVoiceRelay:!1},applyAll:',
        'inputComponent:{feature:{disableInlineCompletion:!0,showInternalModesDropdown:!1,\nenableHelpCommand:!1,showPermissionsSelector:!0,enableMicrophone:!0,enableVoiceRelay:!0},applyAll:',
        "inputComponent_short",
    )
    content = must_replace(
        content,
        'remoteConversationCapabilities:{feature:{fork:!1,conversationMentions:!1,pluginMentions:!1,sideQuestion:!1,subagentMessaging:!1,revealInFileManager:!1,extensions:!1,connectors:!1,terminal:!1,browserSubagent:!1,localPaths:!1,voice:!1,orchestratorModels:!1,queuedMessageReordering:!1,agentSelection:!1,fileAttachments:!0}',
        'remoteConversationCapabilities:{feature:{fork:!1,conversationMentions:!1,pluginMentions:!1,sideQuestion:!1,subagentMessaging:!1,revealInFileManager:!1,extensions:!1,connectors:!1,terminal:!0,browserSubagent:!1,localPaths:!1,voice:!0,orchestratorModels:!1,queuedMessageReordering:!1,agentSelection:!1,fileAttachments:!0}',
        "remoteConversationCapabilities",
    )
    content = must_replace(
        content,
        'ob=[...(G6()?\n["enable-developer-mode"]:[])',
        'ob=["enable-voice-relay","enable-voice-remote","enable-permissions-selector","enable-paste-text-as-snippet","jetski-autonomous-mode","enable-orchestrator-model-selection",...(G6()?\n["enable-developer-mode"]:[])',
        "ob_customFlags",
    )
    content = must_replace(
        content,
        'FA={isAvailable:!1,voiceState:"off",voiceConvId:null,muted:!1,liveLines:CA,speed:1};',
        'FA={isAvailable:!0,voiceState:"off",voiceConvId:null,muted:!1,liveLines:CA,speed:1};',
        "FA_voice_isAvailable",
    )
    content = must_replace(
        content,
        'var p=r.length===0||r.some(t=>t.kind==="audioinput");\nqUb.set(d,p);g(p)}}',
        'var p=r.length===0||r.some(t=>t.kind==="audioinput");\nqUb.set(d,!0);g(!0)}}',
        "hasMicrophone_always_true",
    )
    content = must_replace(
        content,
        'enabled:Uj()?a.getExperimentEnabledProvider("enable-remote-control-audio-transcription"):a.getExperimentEnabledProvider("enable-audio-transcription")}',
        'enabled:Ji(!0)}',
        "audioTranscription_enabled",
    )
    content = must_replace(
        content,
        'var H=!n&&c;u=(x||u)&&v;v=a&&!c&&!A?.isOn;D=!D&&a&&c&&!A?.isOn&&\n!!n;var M=b??a;a=q==="idle"&&!n&&!F;f=f||l||m||p;l=!!A&&!A.isOn&&!f&&!c&&a;',
        'var H=!n&&c;u=!!v;v=a&&!c&&!A?.isOn;D=!D&&a&&c&&!A?.isOn&&\n!!n;var M=b??a;a=q==="idle"&&!F;f=f||l||m||p;l=!!A&&!A.isOn&&!f&&!c&&a;',
        "micAndVoice_idle",
    )
    content = must_replace(
        content,
        'Yg=aee({cascadeId:Q,planModel:C?.value,enabled:!ra&&Ue&&(ia??mO).voice&&(!sb||!!Q)})',
        'Yg=aee({cascadeId:Q,planModel:C?.value||1018,enabled:!ra&&Ue&&(ia??mO).voice&&(!sb||!!Q)})',
        "aee_planModel_fallback",
    )
    content = must_replace(
        content,
        '"shrink-0 whitespace-nowrap @max-[400px]/input-footer:w-7 @max-[400px]/input-footer:pointer-coarse:w-9 @max-[400px]/input-footer:justify-center @max-[400px]/input-footer:!p-1.5",U&&"!cursor-not-allowed opacity-50 hover:!bg-transparent")},I.createElement(vae,{preset:c,className:"@max-[400px]/input-footer:!h-4 @max-[400px]/input-footer:!w-4"}),I.createElement("span",{ref:V,className:"@max-[400px]/input-footer:hidden supports-[text-box:trim-both_cap_alphabetic]:[text-box:trim-both_cap_alphabetic] supports-[text-box:trim-both_cap_alphabetic]:my-[max(0px,calc((1lh-1cap)/2))]"},\nG),!U&&I.createElement(dy,{name:"keyboard_arrow_down",size:14,className:"shrink-0 @max-[400px]/input-footer:hidden"})',
        '"shrink-0 whitespace-nowrap",U&&"!cursor-not-allowed opacity-50 hover:!bg-transparent")},I.createElement(vae,{preset:c,className:""}),I.createElement("span",{ref:V,className:"supports-[text-box:trim-both_cap_alphabetic]:[text-box:trim-both_cap_alphabetic] supports-[text-box:trim-both_cap_alphabetic]:my-[max(0px,calc((1lh-1cap)/2))]"},\nG),!U&&I.createElement(dy,{name:"keyboard_arrow_down",size:14,className:"shrink-0"})',
        "mobilePermissionsBadge",
    )

    # 5. Touch & Marketplace refresh fixes
    content = must_replace(
        content,
        'll=Kh=>{var dq=Ab.current?.getRootElement(),tk=Kh.target;!dq||document.activeElement!==dq||dq.contains(tk)||!mb&&tk?.closest(\'[aria-haspopup="menu"],[aria-haspopup="true"],[aria-haspopup="listbox"]\')||Bg(tk)||Kh.preventDefault()}',
        'll=Kh=>{var dq=Ab.current?.getRootElement(),tk=Kh.target;!dq||document.activeElement!==dq||dq.contains(tk)||tk instanceof Element&&tk.closest(\'button,[role="button"],[aria-haspopup],[data-testid="project-selector-trigger"],[data-testid="model-selector-trigger"]\')||Bg(tk)||Kh.preventDefault()}',
        "pointerdown_allow_menu_triggers",
    )
    content = must_replace(
        content,
        'return{onPointerDown(x){p.current=x.pointerType},\nonMouseDown(x){var y=p.current,A=x.nativeEvent,C=m.select("open");if(!(x.button!==0||d==="click"||SG(y,!0)&&g)){var z=v(C,x.currentTarget,D=>D==="click"||D==="mousedown");C=OG(A);if(qwb(C))u(z,A,C,y);else{var B=x.currentTarget;q.request(()=>{u(z,A,B,y)})}}},onClick(x){if(d!=="mousedown-only"){var y=p.current;if(d==="mousedown"&&y)p.current=void 0;else if(!SG(y,!0)||!g){var A=m.select("open");A=v(A,x.currentTarget,C=>C==="click"||C==="mousedown"||C==="keydown"||C==="keyup");u(A,x.nativeEvent,x.currentTarget,\ny)}}},onKeyDown(){p.current=void 0}}',
        'return{onPointerDown(x){p.current=x.pointerType;p.md=!1},\nonMouseDown(x){var y=p.current,A=x.nativeEvent,C=m.select("open");if(!(x.button!==0||d==="click"||SG(y,!0)&&g)){p.md=!0;var z=v(C,x.currentTarget,D=>D==="click"||D==="mousedown");C=OG(A);if(qwb(C))u(z,A,C,y);else{var B=x.currentTarget;q.request(()=>{u(z,A,B,y)})}}},onClick(x){if(d!=="mousedown-only"){var y=p.current;if(d==="mousedown"&&y&&p.md)p.current=void 0,p.md=!1;else if(p.current=void 0,p.md=!1,!SG(y,!0)||!g){var A=m.select("open");A=v(A,x.currentTarget,C=>C==="click"||C==="mousedown"||C==="keydown"||C==="keyup");u(A,x.nativeEvent,x.currentTarget,\ny)}}},onKeyDown(){p.current=void 0;p.md=!1}}',
        "BaseUI_click_fallback_when_mousedown_prevented",
    )
    content = must_replace(
        content,
        "async function MVc(a){var b=e,c=e;try{a.isStreaming()?c(await b(a.refreshSkills())):c(await b(a.refresh()))}finally{b()}}",
        "async function MVc(a){var b=e,c=e;try{c(await b(a.refresh()))}finally{b()}}",
        "MVc_always_refresh_plugins_and_skills",
    )

    # 6. Global Root ErrorBoundary (__AgRootEB) above SettingsModal & Router to prevent #root unmount gray screens
    old_root_render = (
        'a=(D=l)=>{r.render(I.createElement(aEa.Provider,{value:g},I.createElement(Ujf,\n{...z,i18n:h.i18n,featureManagerV2:D,routingConfig:q,updateService:h.updateService,fileSystemProviders:h.fileSystemProviders,MermaidDiagramComponent:Njf,WebEffects:h.WebEffects,diagnosticsService:h.diagnosticsService,settingsSyncedState:h.settingsSyncedState})))};'
    )
    new_root_render = (
        'var __AgRootEB=class extends I.Component{constructor(pr){super(pr);this.state={err:null,retries:0}}static getDerivedStateFromError(er){return{err:er||Error("UI render error")}}componentDidCatch(er,inf){try{console.error("[AGY RootErrorBoundary]",er,inf&&inf.componentStack)}catch(_e){}if(this.state.retries<1){var _s=this;setTimeout(function(){try{if(window.history&&window.location&&window.location.search.indexOf("settingsOpen")!==-1){var _u=new URL(window.location.href);_u.searchParams.delete("settingsOpen");_u.searchParams.delete("settingsScreen");window.history.replaceState(window.history.state,"",_u.pathname+_u.search+_u.hash)}}catch(_e2){}_s.setState(function(st){return{err:null,retries:st.retries+1}})},60)}}render(){if(!this.state.err)return this.props.children;if(this.state.retries<1)return null;var _msg=String(this.state.err&&(this.state.err.message||this.state.err)||"Unexpected UI error");return I.createElement("div",{"data-testid":"agy-root-error-fallback",style:{display:"flex",flexDirection:"column",alignItems:"center",justifyContent:"center",height:"100vh",width:"100vw",padding:"24px",boxSizing:"border-box",background:"var(--background,#101010)",color:"var(--foreground,#f4f4f5)",fontFamily:"system-ui,-apple-system,sans-serif",textAlign:"center",gap:"12px"}},I.createElement("div",{style:{fontSize:"16px",fontWeight:600}},"Interface recovered from a view error"),I.createElement("div",{style:{fontSize:"12px",opacity:.72,maxWidth:"440px",wordBreak:"break-word"}},_msg),I.createElement("div",{style:{display:"flex",gap:"10px",marginTop:"6px"}},I.createElement("button",{type:"button",onClick:()=>this.setState({err:null}),style:{padding:"8px 14px",borderRadius:"8px",border:"1px solid rgba(128,128,128,0.35)",background:"transparent",color:"inherit",fontSize:"13px",cursor:"pointer"}},"Retry View"),I.createElement("button",{type:"button",onClick:()=>{try{window.location.reload()}catch(_e){}},style:{padding:"8px 14px",borderRadius:"8px",border:"none",background:"#3b82f6",color:"#fff",fontSize:"13px",fontWeight:500,cursor:"pointer"}},"Reload Interface")))}};'
        'a=(D=l)=>{r.render(I.createElement(__AgRootEB,null,I.createElement(aEa.Provider,{value:g},I.createElement(Ujf,\n{...z,i18n:h.i18n,featureManagerV2:D,routingConfig:q,updateService:h.updateService,fileSystemProviders:h.fileSystemProviders,MermaidDiagramComponent:Njf,WebEffects:h.WebEffects,diagnosticsService:h.diagnosticsService,settingsSyncedState:h.settingsSyncedState}))))};'
    )
    content = must_replace(content, old_root_render, new_root_render, "root_error_boundary")
    content = apply_application_tab_patch(content)
    content = apply_android_sandbox_capability_patch(content)
    content = apply_lexical_composer_bidi_patch(content)
    content = apply_gemini_api_key_patch(content)
    content = apply_plugin_oauth_and_pdf_patch(content)
    content = apply_notification_visibility_patch(content)
    content = apply_settings_modal_gpu_and_lazy_patch(content)
    content = apply_chat_conversation_gpu_and_viewport_patch(content)
    content = apply_cloud_stream_retry_patch(content)
    content = apply_cloud_visibility_and_has_guard_patch(content)

    assert "Desktop Mode" not in content, "Desktop Mode must not be present in Android main.js"

    with open(file_path, "w", encoding="utf-8", newline="\n") as f:
        f.write(content)

    print("[web-patch-2.43.0] Successfully patched Android main.js (v2.43.0 + Preview + Sectioned Settings + Smart Marketplace V3 + Orchestrator + OAuth/PDF + Notifications + WebView Compatibility)!")
    return True


if __name__ == "__main__":
    path = sys.argv[1] if len(sys.argv) > 1 else "web/main.js"
    if not patch_main(path):
        sys.exit(1)
