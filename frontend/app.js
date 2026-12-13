(() => {
  "use strict";
  const config = window.CIVICDESK_CONFIG || {};
  const state = { language: "en", accessToken: null, claims: null, response: null, selectedFeedback: null, sources: [], selectedSource: null, busy: false, sourcePage: 0, sourceTotalPages: 0 };
  const strings = {
    en: {brand:"Public service, clearly explained",eyebrow:"CIVIC INFORMATION, GROUNDED IN SOURCES",title:"Get a clear answer.",title2:"See where it comes from.",intro:"Ask about public services and understand the official guidance behind every answer.",verified:"Official sources\nalways visible",signIn:"Sign in",signOut:"Sign out",authTitle:"Sign in to ask CivicDesk",authCopy:"Your question is sent securely to the service. Sign in with your organization’s identity provider to continue.",question:"What would you like to know?",placeholder:"For example: Which documents are needed to apply?",ask:"Ask CivicDesk",privacy:"Avoid sharing personal or sensitive information.",loading:"Looking for current official guidance…",answer:"CIVICDESK EXPLANATION",sources:"Official evidence",caption:"Review the source, not just the summary.",emptyTitle:"Start with a question",emptyCopy:"CivicDesk explains public-service information and shows the official sources used.",grounded:"Grounded in retrieved sources",links:"Direct links to official guidance",languages:"English · हिन्दी · मराठी",feedback:"Was this answer useful?",helpful:"Helpful",notHelpful:"Not helpful",incorrect:"Incorrect information",missing:"Missing information",badCitation:"Incorrect citation",explanation:"Optional explanation",submit:"Send feedback",feedbackDone:"Thank you. Your feedback was recorded.",admin:"Source management",adminEyebrow:"CONTENT OPERATIONS",adminCopy:"Create and review official sources. Publishing controls are restricted to administrators.",refresh:"Refresh",sourcesAdmin:"Sources",newSource:"Add a source",selectTitle:"Select a source",selectCopy:"Choose a source to inspect versions, ingestion, and status.",versions:"Version history",ingestion:"Ingestion activity",addVersion:"Add document version",versionHelp:"Upload a PDF, TXT or Markdown file, or enter up to 1 MB of plain text. New versions require administrator approval before publishing.",upload:"Upload document",publication:"Publication date (optional)",or:"or enter plain text",content:"Document text",saveVersion:"Save text version",sourceRecord:"SOURCE RECORD",sourceDialog:"Add an official source",titleLabel:"Title",organization:"Issuing organization",url:"Official HTTPS URL",jurisdiction:"Jurisdiction",category:"Category code",description:"Description (optional)",sourceDate:"Publication date (optional)",createdNote:"New sources are created as suspended. Add a version, then an administrator can approve and publish it.",cancel:"Cancel",create:"Create source",footer:"Evidence first. Clear explanations second.",health:"Service health",official:"Official source",ai:"AI explanation",notAuthenticated:"Please sign in first.",adminDenied:"This account needs CONTENT_EDITOR or ADMIN access.",noSources:"No sources found.",select:"Select",status:"Status",approve:"Approve",publish:"Publish",activate:"Activate source",suspend:"Suspend source",archive:"Archive source",notAvailable:"Not available",version:"Version",reviewed:"Last reviewed",published:"Published",failed:"Failed",success:"Succeeded",retry:"Retry",loginConfig:"Sign-in is not configured. Set OIDC_ISSUER_URI and OIDC_CLIENT_ID for the frontend deployment.",genericError:"Something went wrong. Please retry.",feedbackLogin:"Sign in to send feedback.",logout:"Signed out.",versionCreated:"Version added. An administrator must approve it before publication.",sourceCreated:"Source created. Add a document version next.",healthError:"Service health is unavailable.",errorPrefix:"Request failed",lastReviewed:"Last reviewed",evidence:"This is an AI-generated explanation based on retrieved sources. Verify important details with the official source.",unsupported:"CivicDesk currently supports Marathi, Hindi, and English.",status_ANSWERED:"Evidence-based answer",status_INSUFFICIENT_EVIDENCE:"Insufficient evidence",status_SOURCE_UNAVAILABLE:"Source unavailable",status_PROCESSING_ERROR:"Could not complete the request",chooseSource:"Choose a source first.",reason:"Reason code",dateLabel:"Date",anonymous:"Your session is active.",ingestionEmpty:"No ingestion attempts recorded.",versionEmpty:"No versions yet.",httpFailed:"The service rejected this request.",retryHint:"No saved answer was changed; you can safely retry.",loadingAdmin:"Loading source records…",showPassage:"Show cited passage",passageLoading:"Loading the official source passage…",passageMissing:"The cited passage is not available." },
    hi: {brand:"लोकसेवा, स्पष्ट रूप में",eyebrow:"आधिकारिक स्रोतों पर आधारित नागरिक जानकारी",title:"स्पष्ट उत्तर पाएँ।",title2:"जानें, जानकारी कहाँ से आई।",intro:"लोकसेवाओं के बारे में पूछें और हर उत्तर के पीछे दिए गए आधिकारिक मार्गदर्शन को देखें।",verified:"आधिकारिक स्रोत\nहमेशा दिखाई देंगे",signIn:"साइन इन",signOut:"साइन आउट",authTitle:"CivicDesk से पूछने के लिए साइन इन करें",authCopy:"आपका प्रश्न सुरक्षित रूप से सेवा को भेजा जाएगा। जारी रखने के लिए अपने संगठन के पहचान प्रदाता से साइन इन करें।",question:"आप क्या जानना चाहते हैं?",placeholder:"उदाहरण: आवेदन के लिए कौन से दस्तावेज़ चाहिए?",ask:"CivicDesk से पूछें",privacy:"व्यक्तिगत या संवेदनशील जानकारी साझा न करें।",loading:"आधिकारिक जानकारी खोजी जा रही है…",answer:"CIVICDESK का स्पष्टीकरण",sources:"आधिकारिक प्रमाण",caption:"सारांश के साथ मूल स्रोत भी देखें।",emptyTitle:"प्रश्न से शुरुआत करें",emptyCopy:"CivicDesk लोकसेवा की जानकारी समझाता है और उपयोग किए गए आधिकारिक स्रोत दिखाता है।",grounded:"प्राप्त स्रोतों पर आधारित",links:"आधिकारिक मार्गदर्शन के सीधे लिंक",languages:"English · हिन्दी · मराठी",feedback:"क्या यह उत्तर उपयोगी था?",helpful:"उपयोगी",notHelpful:"उपयोगी नहीं",incorrect:"गलत जानकारी",missing:"जानकारी अधूरी",badCitation:"गलत उद्धरण",explanation:"वैकल्पिक विवरण",submit:"प्रतिक्रिया भेजें",feedbackDone:"धन्यवाद। आपकी प्रतिक्रिया दर्ज की गई।",admin:"स्रोत प्रबंधन",adminEyebrow:"सामग्री संचालन",adminCopy:"आधिकारिक स्रोत बनाएँ और उनकी समीक्षा करें। प्रकाशन केवल प्रशासक कर सकते हैं।",refresh:"रीफ़्रेश",sourcesAdmin:"स्रोत",newSource:"स्रोत जोड़ें",selectTitle:"स्रोत चुनें",selectCopy:"संस्करण, सामग्री आयात और स्थिति देखने के लिए स्रोत चुनें।",versions:"संस्करण इतिहास",ingestion:"आयात गतिविधि",addVersion:"दस्तावेज़ संस्करण जोड़ें",versionHelp:"PDF, TXT या Markdown अपलोड करें, या 1 MB तक का सादा पाठ दर्ज करें। प्रकाशन से पहले नए संस्करण को प्रशासक की मंज़ूरी चाहिए।",upload:"दस्तावेज़ अपलोड करें",publication:"प्रकाशन तिथि (वैकल्पिक)",or:"या सादा पाठ दर्ज करें",content:"दस्तावेज़ का पाठ",saveVersion:"पाठ संस्करण सहेजें",sourceRecord:"स्रोत रिकॉर्ड",sourceDialog:"आधिकारिक स्रोत जोड़ें",titleLabel:"शीर्षक",organization:"जारी करने वाला विभाग",url:"आधिकारिक HTTPS URL",jurisdiction:"क्षेत्राधिकार",category:"श्रेणी कोड",description:"विवरण (वैकल्पिक)",sourceDate:"प्रकाशन तिथि (वैकल्पिक)",createdNote:"नए स्रोत निलंबित स्थिति में बनते हैं। संस्करण जोड़ने के बाद प्रशासक उसे मंज़ूर और प्रकाशित कर सकता है।",cancel:"रद्द करें",create:"स्रोत बनाएँ",footer:"पहले प्रमाण। फिर स्पष्ट व्याख्या।",health:"सेवा स्थिति",official:"आधिकारिक स्रोत",ai:"AI का स्पष्टीकरण",notAuthenticated:"कृपया पहले साइन इन करें।",adminDenied:"इस खाते को CONTENT_EDITOR या ADMIN की अनुमति चाहिए।",noSources:"कोई स्रोत नहीं मिला।",select:"चुनें",status:"स्थिति",approve:"मंज़ूर करें",publish:"प्रकाशित करें",activate:"स्रोत सक्रिय करें",suspend:"निलंबित करें",archive:"संग्रहीत करें",notAvailable:"उपलब्ध नहीं",version:"संस्करण",reviewed:"अंतिम समीक्षा",published:"प्रकाशित",failed:"विफल",success:"सफल",retry:"पुनः प्रयास",loginConfig:"साइन इन कॉन्फ़िगर नहीं है। फ्रंटएंड में OIDC_ISSUER_URI और OIDC_CLIENT_ID सेट करें।",genericError:"कुछ गलत हुआ। कृपया फिर प्रयास करें।",feedbackLogin:"प्रतिक्रिया भेजने के लिए साइन इन करें।",logout:"साइन आउट हो गया।",versionCreated:"संस्करण जोड़ा गया। प्रकाशन से पहले प्रशासक की मंज़ूरी आवश्यक है।",sourceCreated:"स्रोत बनाया गया। अब दस्तावेज़ संस्करण जोड़ें।",healthError:"सेवा की स्थिति उपलब्ध नहीं है।",errorPrefix:"अनुरोध विफल",lastReviewed:"अंतिम समीक्षा",evidence:"यह प्राप्त स्रोतों पर आधारित AI व्याख्या है। महत्वपूर्ण जानकारी के लिए आधिकारिक स्रोत देखें।",unsupported:"CivicDesk अभी मराठी, हिंदी और अंग्रेज़ी का समर्थन करता है।",status_ANSWERED:"स्रोत-आधारित उत्तर",status_INSUFFICIENT_EVIDENCE:"पर्याप्त प्रमाण नहीं",status_SOURCE_UNAVAILABLE:"स्रोत उपलब्ध नहीं",status_PROCESSING_ERROR:"अनुरोध पूरा नहीं हुआ",chooseSource:"पहले स्रोत चुनें।",reason:"कारण कोड",dateLabel:"तिथि",anonymous:"आपका सत्र सक्रिय है।",ingestionEmpty:"कोई आयात प्रयास दर्ज नहीं है।",versionEmpty:"अभी कोई संस्करण नहीं है।",httpFailed:"सेवा ने अनुरोध स्वीकार नहीं किया।",retryHint:"सहेजे गए उत्तर में बदलाव नहीं हुआ; आप सुरक्षित रूप से फिर प्रयास कर सकते हैं।",loadingAdmin:"स्रोत रिकॉर्ड लोड हो रहे हैं…" },
    mr: {brand:"सार्वजनिक सेवा, सोप्या शब्दांत",eyebrow:"अधिकृत स्रोतांवर आधारित नागरी माहिती",title:"स्पष्ट उत्तर मिळवा.",title2:"माहितीचा स्रोत पाहा.",intro:"सार्वजनिक सेवांबद्दल विचारा आणि प्रत्येक उत्तरामागील अधिकृत मार्गदर्शन समजून घ्या.",verified:"अधिकृत स्रोत\nनेहमी दिसतील",signIn:"साइन इन",signOut:"साइन आउट",authTitle:"CivicDesk ला विचारण्यासाठी साइन इन करा",authCopy:"तुमचा प्रश्न सुरक्षितपणे सेवेकडे पाठवला जाईल. पुढे जाण्यासाठी संस्थेच्या ओळख प्रदात्याद्वारे साइन इन करा.",question:"तुम्हाला काय जाणून घ्यायचे आहे?",placeholder:"उदाहरण: अर्जासाठी कोणती कागदपत्रे आवश्यक आहेत?",ask:"CivicDesk ला विचारा",privacy:"वैयक्तिक किंवा संवेदनशील माहिती शेअर करू नका.",loading:"अधिकृत मार्गदर्शन शोधत आहे…",answer:"CIVICDESK चे स्पष्टीकरण",sources:"अधिकृत पुरावा",caption:"सारांशासोबत मूळ स्रोतही तपासा.",emptyTitle:"प्रश्नाने सुरुवात करा",emptyCopy:"CivicDesk सार्वजनिक सेवेची माहिती समजावते आणि वापरलेले अधिकृत स्रोत दाखवते.",grounded:"मिळालेल्या स्रोतांवर आधारित",links:"अधिकृत मार्गदर्शनाचे थेट दुवे",languages:"English · हिन्दी · मराठी",feedback:"हे उत्तर उपयुक्त होते का?",helpful:"उपयुक्त",notHelpful:"उपयुक्त नाही",incorrect:"चुकीची माहिती",missing:"माहिती अपूर्ण",badCitation:"चुकीचा संदर्भ",explanation:"ऐच्छिक स्पष्टीकरण",submit:"अभिप्राय पाठवा",feedbackDone:"धन्यवाद. तुमचा अभिप्राय नोंदवला आहे.",admin:"स्रोत व्यवस्थापन",adminEyebrow:"माहिती व्यवस्थापन",adminCopy:"अधिकृत स्रोत तयार करा व तपासा. प्रकाशित करण्याचा अधिकार फक्त प्रशासकांना आहे.",refresh:"रिफ्रेश",sourcesAdmin:"स्रोत",newSource:"स्रोत जोडा",selectTitle:"स्रोत निवडा",selectCopy:"आवृत्त्या, माहिती आयात आणि स्थिती तपासण्यासाठी स्रोत निवडा.",versions:"आवृत्ती इतिहास",ingestion:"आयात क्रियाकलाप",addVersion:"दस्तऐवजाची आवृत्ती जोडा",versionHelp:"PDF, TXT किंवा Markdown फाइल अपलोड करा किंवा 1 MB पर्यंतचा मजकूर द्या. प्रकाशित करण्यापूर्वी प्रशासकाची मंजुरी आवश्यक आहे.",upload:"दस्तऐवज अपलोड करा",publication:"प्रकाशन दिनांक (ऐच्छिक)",or:"किंवा साधा मजकूर भरा",content:"दस्तऐवजाचा मजकूर",saveVersion:"मजकूर आवृत्ती जतन करा",sourceRecord:"स्रोत नोंद",sourceDialog:"अधिकृत स्रोत जोडा",titleLabel:"शीर्षक",organization:"जारी करणारी संस्था",url:"अधिकृत HTTPS URL",jurisdiction:"अधिकारक्षेत्र",category:"श्रेणी कोड",description:"वर्णन (ऐच्छिक)",sourceDate:"प्रकाशन दिनांक (ऐच्छिक)",createdNote:"नवीन स्रोत निलंबित स्थितीत तयार होतात. आवृत्ती जोडल्यानंतर प्रशासक ती मंजूर व प्रकाशित करू शकतो.",cancel:"रद्द करा",create:"स्रोत तयार करा",footer:"आधी पुरावा. मग स्पष्ट स्पष्टीकरण.",health:"सेवेची स्थिती",official:"अधिकृत स्रोत",ai:"AI स्पष्टीकरण",notAuthenticated:"कृपया प्रथम साइन इन करा.",adminDenied:"या खात्याला CONTENT_EDITOR किंवा ADMIN परवानगी आवश्यक आहे.",noSources:"स्रोत आढळले नाहीत.",select:"निवडा",status:"स्थिती",approve:"मंजूर करा",publish:"प्रकाशित करा",activate:"स्रोत सक्रिय करा",suspend:"निलंबित करा",archive:"संग्रहित करा",notAvailable:"उपलब्ध नाही",version:"आवृत्ती",reviewed:"शेवटचे पुनरावलोकन",published:"प्रकाशित",failed:"अयशस्वी",success:"यशस्वी",retry:"पुन्हा प्रयत्न",loginConfig:"साइन इन कॉन्फिगर नाही. फ्रंटएंडमध्ये OIDC_ISSUER_URI आणि OIDC_CLIENT_ID सेट करा.",genericError:"काहीतरी चुकले. कृपया पुन्हा प्रयत्न करा.",feedbackLogin:"अभिप्राय पाठवण्यासाठी साइन इन करा.",logout:"साइन आउट झाले.",versionCreated:"आवृत्ती जोडली. प्रकाशित करण्यापूर्वी प्रशासकाची मंजुरी आवश्यक आहे.",sourceCreated:"स्रोत तयार झाला. आता दस्तऐवजाची आवृत्ती जोडा.",healthError:"सेवेची स्थिती उपलब्ध नाही.",unsupported:"CivicDesk सध्या मराठी, हिंदी आणि इंग्रजीला समर्थन देते.",status_ANSWERED:"पुराव्यावर आधारित उत्तर",status_INSUFFICIENT_EVIDENCE:"पुरेसा पुरावा नाही",status_SOURCE_UNAVAILABLE:"स्रोत उपलब्ध नाही",status_PROCESSING_ERROR:"विनंती पूर्ण झाली नाही",chooseSource:"प्रथम स्रोत निवडा.",reason:"कारण कोड",dateLabel:"दिनांक",anonymous:"तुमचे सत्र सक्रिय आहे.",ingestionEmpty:"आयात प्रयत्न नोंदवलेला नाही.",versionEmpty:"अद्याप आवृत्त्या नाहीत.",httpFailed:"सेवेने विनंती नाकारली.",retryHint:"जतन केलेल्या उत्तरात बदल झाला नाही; पुन्हा प्रयत्न करू शकता.",loadingAdmin:"स्रोत नोंदी लोड होत आहेत…" }
  };
  const byId = id => document.getElementById(id);
  const t = key => (strings[state.language] || strings.en)[key] || strings.en[key] || key;
  const escapeHtml = value => String(value ?? "").replace(/[&<>"']/g, char => ({ "&":"&amp;","<":"&lt;",">":"&gt;",'"':"&quot;","'":"&#39;" }[char]));
  const safeDate = value => value ? new Date(/^\d{4}-\d\d-\d\d$/.test(value) ? `${value}T12:00:00` : value).toLocaleDateString(state.language, {year:"numeric",month:"short",day:"numeric"}) : t("notAvailable");
  const apiError = async response => {
    if (response.status === 401) { state.accessToken = null; state.claims = null; updateAuth(); return t("notAuthenticated"); }
    if (response.status === 403) return t("adminDenied");
    try { const body = await response.json(); return body.errorCode ? `${t("httpFailed")} (${body.errorCode})` : `${t("httpFailed")} (${response.status})`; }
    catch { return `${t("errorPrefix")} (${response.status})`; }
  };
  async function api(path, options = {}) {
    const headers = new Headers(options.headers || {});
    if (state.accessToken) headers.set("Authorization", `Bearer ${state.accessToken}`);
    if (options.body && !(options.body instanceof FormData)) headers.set("Content-Type","application/json");
    const response = await fetch(path, {...options,headers});
    if (!response.ok) throw new Error(await apiError(response));
    if (response.status === 204) return null;
    return response.json();
  }
  function decodeJwt(token) {
    try { const data = token.split(".")[1].replace(/-/g,"+").replace(/_/g,"/"); return JSON.parse(decodeURIComponent(Array.from(atob(data), c => `%${c.charCodeAt(0).toString(16).padStart(2,"0")}`).join(""))); } catch { return {}; }
  }
  function roles() {
    const claim = state.claims?.[config.rolesClaim || "roles"];
    return (Array.isArray(claim) ? claim : typeof claim === "string" ? [claim] : []).filter(role => typeof role === "string");
  }
  function isEditor() { return roles().some(role => ["ADMIN","CONTENT_EDITOR"].includes(role)); }
  function isAdmin() { return roles().includes("ADMIN"); }
  function updateAuth() {
    const signedIn = !!state.accessToken;
    byId("login-button").classList.toggle("hidden",signedIn);
    byId("logout-button").classList.toggle("hidden",!signedIn);
    byId("admin-nav").classList.toggle("hidden",!signedIn||!isEditor());
    byId("auth-notice").classList.toggle("hidden",signedIn);
    byId("chat-form").classList.toggle("hidden",!signedIn);
    if (!signedIn) { byId("admin-content").classList.add("hidden"); byId("admin-login-notice").classList.remove("hidden"); byId("admin-login-copy").textContent=config.issuer&&config.clientId?t("notAuthenticated"):t("loginConfig"); }
    else { byId("admin-login-notice").classList.add("hidden"); }
    byId("auth-notice-button").textContent=t("signIn");
  }
  async function discovery() {
    const issuer = (config.issuer || "").replace(/\/+$/,"");
    if (!issuer || !config.clientId) throw new Error(t("loginConfig"));
    const response = await fetch(`${issuer}/.well-known/openid-configuration`);
    if (!response.ok) throw new Error(t("genericError"));
    const metadata = await response.json();
    if (metadata.issuer !== issuer || !metadata.authorization_endpoint || !metadata.token_endpoint) throw new Error(t("genericError"));
    return metadata;
  }
  function randomString(length=64) { const bytes=crypto.getRandomValues(new Uint8Array(length)); return btoa(String.fromCharCode(...bytes)).replace(/\+/g,"-").replace(/\//g,"_").replace(/=+$/,""); }
  async function login() {
    try {
      const metadata=await discovery(), verifier=randomString(), stateValue=randomString(32);
      const digest=await crypto.subtle.digest("SHA-256",new TextEncoder().encode(verifier));
      const challenge=btoa(String.fromCharCode(...new Uint8Array(digest))).replace(/\+/g,"-").replace(/\//g,"_").replace(/=+$/,"");
      sessionStorage.setItem("civicdesk_oidc",JSON.stringify({state:stateValue,verifier,issuer:metadata.issuer}));
      const url=new URL(metadata.authorization_endpoint);
      url.search=new URLSearchParams({response_type:"code",client_id:config.clientId,redirect_uri:location.origin+"/",scope:"openid profile",state:stateValue,code_challenge:challenge,code_challenge_method:"S256",prompt:"select_account"}).toString();
      location.assign(url);
    } catch (error) { showError("error-panel",error.message); }
  }
  async function finishLogin() {
    const params=new URLSearchParams(location.search), code=params.get("code");
    if (!code) return;
    const saved=sessionStorage.getItem("civicdesk_oidc");
    sessionStorage.removeItem("civicdesk_oidc");
    history.replaceState(null,"",location.pathname+location.hash);
    if (!saved) throw new Error(t("genericError"));
    const flow=JSON.parse(saved);
    if (params.get("state")!==flow.state || flow.issuer!==(config.issuer||"").replace(/\/+$/,"")) throw new Error(t("genericError"));
    const metadata=await discovery();
    const response=await fetch(metadata.token_endpoint,{method:"POST",headers:{"Content-Type":"application/x-www-form-urlencoded"},body:new URLSearchParams({grant_type:"authorization_code",client_id:config.clientId,code,redirect_uri:location.origin+"/",code_verifier:flow.verifier})});
    if (!response.ok) throw new Error(t("genericError"));
    const tokens=await response.json();
    if (!tokens.access_token) throw new Error(t("genericError"));
    state.accessToken=tokens.access_token; state.claims=decodeJwt(tokens.access_token); updateAuth();
  }
  function logout() { state.accessToken=null;state.claims=null;state.response=null;updateAuth();renderChat();if(location.hash==="#admin")location.hash="#chat";showToast(t("logout")); }
  function translate() {
    const map={"brand-subtitle":"brand","hero-eyebrow":"eyebrow","hero-copy":"intro","verified-label":"verified","login-button":"signIn","logout-button":"signOut","auth-title":"authTitle","auth-copy":"authCopy","question-label":"question","ask-label":"ask","privacy-note":"privacy","loading-label":"loading","answer-eyebrow":"answer","sources-title":"sources","sources-caption":"caption","feedback-question":"feedback","feedback-explanation-label":"explanation","feedback-submit":"submit","empty-title":"emptyTitle","empty-copy":"emptyCopy","trust-grounded":"grounded","trust-links":"links","trust-languages":"languages","admin-eyebrow":"adminEyebrow","admin-title":"admin","admin-copy":"adminCopy","refresh-label":"refresh","sources-admin-title":"sourcesAdmin","new-source-label":"newSource","select-source-title":"selectTitle","select-source-copy":"selectCopy","versions-title":"versions","ingestion-title":"ingestion","add-version-summary":"addVersion","version-help":"versionHelp","upload-label":"upload","publication-label":"publication","or-label":"or","content-label":"content","save-version-button":"saveVersion","new-source-eyebrow":"sourceRecord","source-dialog-title":"sourceDialog","title-label":"titleLabel","organization-label":"organization","url-label":"url","jurisdiction-label":"jurisdiction","category-label":"category","description-label":"description","source-publication-label":"sourceDate","source-created-note":"createdNote","cancel-source":"cancel","create-source-submit":"create","footer-note":"footer","health-link":"health"};
    for (const [id,key] of Object.entries(map)) {const node=byId(id);if(node){if(node.tagName==="INPUT"||node.tagName==="TEXTAREA")node.placeholder=key==="question"?t("placeholder"):node.placeholder;else node.textContent=t(key);}}
    byId("hero-title").innerHTML=`${escapeHtml(t("title"))}<br><em>${escapeHtml(t("title2"))}</em>`;
    byId("question").placeholder=t("placeholder");
    byId("language").value=state.language;
    byId("char-count").textContent=`${byId("question").value.length} / 8000`;
    if(state.response) renderAnswer(state.response);
  }
  function showError(id,message) {const box=byId(id);box.textContent=message;box.classList.remove("hidden");}
  function hideError(id) {byId(id).classList.add("hidden");}
  let toastTimer;
  function showToast(message) {const toast=byId("toast");toast.textContent=message;toast.classList.remove("hidden");clearTimeout(toastTimer);toastTimer=setTimeout(()=>toast.classList.add("hidden"),4000);}
  function renderChat() {
    byId("empty-state").classList.toggle("hidden",!!state.response);
    byId("answer-panel").classList.toggle("hidden",!state.response);
    if(state.response)renderAnswer(state.response);
  }
  function citationHtml(citation,index) {
    const url=String(citation.officialUrl||"");
    let safeUrl="#"; try { const parsed=new URL(url); if(parsed.protocol==="https:")safeUrl=parsed.href; } catch {}
    return `<article class="citation-item"><h3>${escapeHtml(citation.documentTitle||t("official"))}</h3><p class="citation-org">${escapeHtml(citation.issuingOrganization||"")}${citation.sectionHeading?` · ${escapeHtml(citation.sectionHeading)}`:""}</p><a href="${escapeHtml(safeUrl)}" target="_blank" rel="noopener noreferrer">${escapeHtml(t("official"))} ↗</a><div class="citation-dates">${escapeHtml(t("published"))}: ${escapeHtml(safeDate(citation.publicationDate))}<br>${escapeHtml(t("lastReviewed"))}: ${escapeHtml(safeDate(citation.lastReviewedDate))}</div><details data-citation-details data-source="${escapeHtml(citation.sourceId)}" data-version="${escapeHtml(citation.sourceVersionId)}" data-chunk="${escapeHtml(citation.chunkId)}"><summary>${escapeHtml(t("showPassage"))}</summary><p class="citation-excerpt muted">${escapeHtml(t("passageLoading"))}</p></details></article>`;
  }
  function renderAnswer(answer) {
    const status=answer.status||"PROCESSING_ERROR", label=t(`status_${status}`);
    byId("answer-status").textContent=label;byId("answer-status").className=`status-pill ${status==="ANSWERED"?"":"warning"}`;
    byId("answer-text").textContent=answer.answer||answer.insufficientEvidenceExplanation||t("genericError");
    byId("evidence-note").textContent=answer.evidenceValidationNote||((status==="ANSWERED")?t("evidence"):"");
    byId("evidence-note").classList.toggle("hidden",!byId("evidence-note").textContent);
    const lang=answer.answerLanguage||answer.language||"und";
    byId("answer-meta").textContent=`${t("ai")} · ${lang}${answer.requestId?` · ${answer.requestId}`:""}`;
    const citations=Array.isArray(answer.citations)?answer.citations:[];
    byId("citation-list").innerHTML=citations.length?citations.map(citationHtml).join(""):`<p class="muted">${escapeHtml(answer.insufficientEvidenceExplanation||t("status_INSUFFICIENT_EVIDENCE"))}</p>`;
    byId("feedback-area").classList.toggle("hidden",!answer.requestId);
    byId("feedback-result").textContent="";
    byId("feedback-form").classList.add("hidden");
    state.selectedFeedback=null;
    const controls=[["HELPFUL","helpful"],["NOT_HELPFUL","notHelpful"],["INCORRECT_INFORMATION","incorrect"],["MISSING_INFORMATION","missing"],["INCORRECT_CITATION","badCitation"]];
    byId("feedback-buttons").innerHTML=controls.map(([value,key])=>`<button type="button" data-feedback="${value}">${escapeHtml(t(key))}</button>`).join("");
    byId("answer-panel").classList.remove("hidden");byId("empty-state").classList.add("hidden");
  }
  async function sendQuestion(event) {
    event.preventDefault();hideError("error-panel");
    if(!state.accessToken){await login();return;}
    const question=byId("question").value.trim();if(!question)return;
    if(state.busy)return;state.busy=true;byId("ask-button").disabled=true;byId("loading-panel").classList.remove("hidden");byId("answer-panel").classList.add("hidden");
    try {state.response=await api("/api/v1/civicdesk/chat",{method:"POST",body:JSON.stringify({question,language:state.language})});renderChat();}
    catch(error){showError("error-panel",`${error.message} ${t("retryHint")}`);}
    finally{state.busy=false;byId("ask-button").disabled=false;byId("loading-panel").classList.add("hidden");}
  }
  async function sendFeedback(event) {
    event.preventDefault();if(!state.accessToken){showToast(t("feedbackLogin"));return;}
    try {await api("/api/v1/civicdesk/feedback",{method:"POST",body:JSON.stringify({requestId:state.response.requestId,type:state.selectedFeedback,explanation:byId("feedback-explanation").value.trim()||null})});byId("feedback-result").textContent=t("feedbackDone");byId("feedback-form").classList.add("hidden");}
    catch(error){byId("feedback-result").textContent=error.message;}
  }
  function textDate(id) {return byId(id).value||null;}
  function renderAdminSources() {
    byId("source-total").textContent=String(state.sourceTotalElements);
    byId("source-list").innerHTML=state.sources.length?state.sources.map(source=>`<button type="button" data-source="${escapeHtml(source.id)}" class="${state.selectedSource?.id===source.id?"active":""}"><strong>${escapeHtml(source.title)}</strong><small>${escapeHtml(source.status)} · ${source.currentVersionNumber?`${escapeHtml(t("version"))} ${escapeHtml(source.currentVersionNumber)}`:t("versionEmpty")}</small></button>`).join(""):`<p class="muted">${escapeHtml(t("noSources"))}</p>`;
    const pagination=byId("source-pagination");
    pagination.classList.toggle("hidden",state.sourceTotalPages<2);
    byId("source-page-indicator").textContent=`${state.sourcePage+1} / ${state.sourceTotalPages}`;
    byId("source-prev").disabled=state.sourcePage===0;
    byId("source-next").disabled=state.sourcePage+1>=state.sourceTotalPages;
  }
  function renderSelectedSource(source) {
    state.selectedSource=source;renderAdminSources();
    byId("admin-empty").classList.add("hidden");byId("source-detail").classList.remove("hidden");
    byId("detail-status").textContent=source.status;byId("detail-status").className=`status-pill ${source.status==="ACTIVE"?"":"warning"}`;
    byId("detail-name").textContent=source.title;byId("detail-description").textContent=source.description||source.issuingOrganization;
    const link=byId("detail-official-link");link.href=source.officialUrl;link.textContent=t("official")+" ↗";
    byId("admin-actions").innerHTML="";
    if(isAdmin()&&source.status!=="ARCHIVED") {
      if(source.status==="SUSPENDED"&&source.currentVersionId) addAction("activate","ACTIVE","VERIFIED");
      if(source.status==="ACTIVE") addAction("suspend","SUSPENDED","REVIEW");
      addAction("archive","ARCHIVED","RETIRED","button-danger");
    }
    byId("add-version-details").classList.toggle("hidden",!isEditor()||source.status==="ARCHIVED");
    loadVersions(source.id);loadIngestion(source.id);
  }
  function addAction(label,status,reason,kind="button-outline") {
    const button=document.createElement("button");button.type="button";button.className=`button ${kind}`;button.textContent=t(label);button.addEventListener("click",()=>changeStatus(status,reason));byId("admin-actions").append(button);
  }
  async function loadVersions(sourceId) {
    const list=byId("version-list");list.innerHTML=`<p class="muted">${escapeHtml(t("loadingAdmin"))}</p>`;
    try {
      const versions=await api(`/api/v1/admin/sources/${encodeURIComponent(sourceId)}/versions`);
      list.innerHTML=versions.length?versions.map(version=>`<article class="version-card"><div class="version-card-head"><strong>${escapeHtml(t("version"))} ${escapeHtml(version.versionNumber)}</strong><span class="status-pill ${version.status==="PUBLISHED"?"":"warning"}">${escapeHtml(version.status)}</span></div><p>${escapeHtml(t("dateLabel"))}: ${escapeHtml(safeDate(version.publicationDate))}<br>${escapeHtml(t("reviewed"))}: ${escapeHtml(safeDate(version.reviewDate))}</p>${isAdmin()&&version.status==="READY_FOR_REVIEW"?`<div class="version-actions"><button class="button button-outline" data-approve="${escapeHtml(version.id)}">${escapeHtml(t("approve"))}</button></div>`:""}${isAdmin()&&version.status==="APPROVED"?`<div class="version-actions"><button class="button button-primary" data-publish="${escapeHtml(version.id)}">${escapeHtml(t("publish"))}</button></div>`:""}</article>`).join(""):`<p class="muted">${escapeHtml(t("versionEmpty"))}</p>`;
    } catch(error){list.innerHTML=`<p class="notice-error">${escapeHtml(error.message)}</p>`;}
  }
  async function loadIngestion(sourceId) {
    const list=byId("ingestion-list");list.innerHTML=`<p class="muted">${escapeHtml(t("loadingAdmin"))}</p>`;
    try {
      const attempts=await api(`/api/v1/admin/sources/${encodeURIComponent(sourceId)}/ingestion-attempts`);
      list.innerHTML=attempts.length?attempts.map(item=>`<article class="ingestion-card"><strong>${escapeHtml(item.status==="FAILED"?t("failed"):t("success"))} · ${escapeHtml(item.errorCode||item.status)}</strong><p>${escapeHtml(safeDate(item.createdAt))}</p></article>`).join(""):`<p class="muted">${escapeHtml(t("ingestionEmpty"))}</p>`;
    } catch(error){list.innerHTML=`<p class="notice-error">${escapeHtml(error.message)}</p>`;}
  }
  async function loadCitationPassage(details) {
    if(details.dataset.loaded)return;
    details.dataset.loaded="true";
    const output=details.querySelector(".citation-excerpt");
    try {
      const chunks=await api(`/api/v1/sources/${encodeURIComponent(details.dataset.source)}/versions/${encodeURIComponent(details.dataset.version)}/chunks`);
      const chunk=chunks.find(item=>item.id===details.dataset.chunk);
      output.textContent=chunk?.text||t("passageMissing");
    } catch { output.textContent=t("passageMissing"); }
  }
  async function loadAdmin() {
    hideError("admin-error");
    if(!state.accessToken){updateAuth();return;}
    if(!isEditor()){showError("admin-error",t("adminDenied"));return;}
    byId("admin-content").classList.remove("hidden");
    byId("source-list").innerHTML=`<p class="muted">${escapeHtml(t("loadingAdmin"))}</p>`;
    try {
      const page=await api(`/api/v1/admin/sources?page=${state.sourcePage}&size=100`);state.sources=page.content||[];state.sourceTotalPages=page.totalPages||0;state.sourceTotalElements=page.totalElements||0;
      renderAdminSources();
      if(state.selectedSource){const current=state.sources.find(source=>source.id===state.selectedSource.id);if(current)renderSelectedSource(current);else state.selectedSource=null;}
      if(!state.selectedSource){byId("source-detail").classList.add("hidden");byId("admin-empty").classList.remove("hidden");}
    } catch(error){showError("admin-error",error.message);}
  }
  async function changeStatus(status,reason) {
    const source=state.selectedSource;if(!source)return;
    try {await api(`/api/v1/admin/sources/${encodeURIComponent(source.id)}/status`,{method:"PATCH",body:JSON.stringify({status,reasonCode:reason})});showToast(`${t("status")}: ${status}`);await loadAdmin();}
    catch(error){showError("admin-error",error.message);}
  }
  async function approveVersion(versionId,publish=false) {
    const source=state.selectedSource;if(!source)return;
    const operation=publish?"publish":"approve";
    try {await api(`/api/v1/admin/sources/${encodeURIComponent(source.id)}/versions/${encodeURIComponent(versionId)}/${operation}`,{method:"POST"});showToast(t(operation));await loadVersions(source.id);await loadAdmin();}
    catch(error){showError("admin-error",error.message);}
  }
  async function submitSource(event) {
    event.preventDefault();if(!state.accessToken||!isEditor())return;
    const payload={title:byId("source-title").value.trim(),description:byId("source-description").value.trim()||null,issuingOrganization:byId("source-organization").value.trim(),officialUrl:byId("source-url").value.trim(),jurisdiction:byId("source-jurisdiction").value,category:byId("source-category").value.trim(),publicationDate:textDate("source-published")};
    try {const source=await api("/api/v1/admin/sources",{method:"POST",body:JSON.stringify(payload)});byId("source-dialog").close();byId("source-form").reset();showToast(t("sourceCreated"));await loadAdmin();const created=state.sources.find(item=>item.id===source.id);if(created)renderSelectedSource(created);}
    catch(error){showError("admin-error",error.message);}
  }
  async function uploadVersion() {
    if(!state.selectedSource){showToast(t("chooseSource"));return;}
    const file=byId("source-file").files[0];if(!file){showToast(t("genericError"));return;}
    const data=new FormData();data.append("file",file);if(textDate("publication-date"))data.append("publicationDate",textDate("publication-date"));
    byId("upload-button").disabled=true;
    try {await api(`/api/v1/admin/sources/${encodeURIComponent(state.selectedSource.id)}/versions/ingest`,{method:"POST",body:data});byId("source-file").value="";showToast(t("versionCreated"));await loadVersions(state.selectedSource.id);await loadIngestion(state.selectedSource.id);}
    catch(error){showError("admin-error",error.message);await loadIngestion(state.selectedSource.id);}
    finally{byId("upload-button").disabled=false;}
  }
  async function saveTextVersion() {
    if(!state.selectedSource){showToast(t("chooseSource"));return;}
    const content=byId("version-content").value.trim();if(!content){showToast(t("genericError"));return;}
    try {await api(`/api/v1/admin/sources/${encodeURIComponent(state.selectedSource.id)}/versions`,{method:"POST",body:JSON.stringify({content,publicationDate:textDate("publication-date")})});byId("version-content").value="";showToast(t("versionCreated"));await loadVersions(state.selectedSource.id);await loadIngestion(state.selectedSource.id);}
    catch(error){showError("admin-error",error.message);await loadIngestion(state.selectedSource.id);}
  }
  function route() {
    const admin=location.hash==="#admin";
    byId("chat-screen").classList.toggle("hidden",admin);byId("admin-screen").classList.toggle("hidden",!admin);
    if(admin)loadAdmin();else renderChat();
  }
  function bind() {
    byId("language").addEventListener("change",event=>{state.language=event.target.value;document.documentElement.lang=state.language;translate();});
    byId("login-button").addEventListener("click",login);byId("auth-notice-button").addEventListener("click",login);byId("admin-login-button").addEventListener("click",login);byId("logout-button").addEventListener("click",logout);
    byId("chat-form").addEventListener("submit",sendQuestion);byId("question").addEventListener("input",()=>byId("char-count").textContent=`${byId("question").value.length} / 8000`);
    byId("feedback-form").addEventListener("submit",sendFeedback);
    byId("citation-list").addEventListener("toggle",event=>{const details=event.target.closest("[data-citation-details]");if(details?.open)loadCitationPassage(details);},true);
    byId("feedback-buttons").addEventListener("click",event=>{const button=event.target.closest("[data-feedback]");if(!button)return;state.selectedFeedback=button.dataset.feedback;byId("feedback-form").classList.remove("hidden");byId("feedback-submit").textContent=t("submit");byId("feedback-result").textContent="";});
    byId("refresh-admin").addEventListener("click",loadAdmin);byId("new-source-button").addEventListener("click",()=>{if(!isEditor()){showError("admin-error",t("adminDenied"));return;}byId("source-dialog").showModal();});
    byId("source-prev").addEventListener("click",()=>{if(state.sourcePage>0){state.sourcePage--;loadAdmin();}});
    byId("source-next").addEventListener("click",()=>{if(state.sourcePage+1<state.sourceTotalPages){state.sourcePage++;loadAdmin();}});
    byId("source-form").addEventListener("submit",submitSource);byId("upload-button").addEventListener("click",uploadVersion);byId("save-version-button").addEventListener("click",saveTextVersion);
    byId("source-list").addEventListener("click",event=>{const button=event.target.closest("[data-source]");if(button){const source=state.sources.find(item=>item.id===button.dataset.source);if(source)renderSelectedSource(source);}});
    byId("version-list").addEventListener("click",event=>{const approve=event.target.closest("[data-approve]"),publish=event.target.closest("[data-publish]");if(approve)approveVersion(approve.dataset.approve);if(publish)approveVersion(publish.dataset.publish,true);});
    window.addEventListener("hashchange",route);
  }
  async function init() {
    bind();translate();updateAuth();
    try {await finishLogin();updateAuth();} catch(error){showError("error-panel",error.message);state.accessToken=null;state.claims=null;}
    route();
  }
  init();
})();
