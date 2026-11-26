export type Tokens={accessToken:string;refreshToken:string;expiresIn:number};
let tokens:Tokens|null=null;let refreshing:Promise<Tokens>|null=null;
export const session=()=>tokens;
export function setSession(t:Tokens|null){tokens=t;}
export async function api<T=any>(path:string,method='GET',body?:unknown,retry=true):Promise<T>{
 const r=await fetch('/api'+path,{method,headers:{...(body!==undefined?{'Content-Type':'application/json'}:{}),...(tokens?{Authorization:'Bearer '+tokens.accessToken}:{})},...(body!==undefined?{body:JSON.stringify(body)}:{})});
 if(r.status===401&&tokens&&retry&&!path.startsWith('/auth/')){try{const old=tokens; if(!refreshing)refreshing=api<Tokens>('/auth/refresh','POST',{refreshToken:old.refreshToken},false).finally(()=>{refreshing=null}); const next=await refreshing;if(!tokens)throw Error('Signed out');setSession(next);}catch{setSession(null);window.dispatchEvent(new Event('session-expired'));throw Error('Session expired. Please sign in again.');}return api<T>(path,method,body,false);}
 if(!r.ok){let msg='Request failed ('+r.status+')';try{const j=await r.json();msg=j.error||j.message||msg;}catch{}throw Error(msg);}
 if(r.headers.get('content-type')?.includes('image/svg+xml'))return await r.text() as T;
 const s=await r.text();return (s?JSON.parse(s):undefined) as T;
}
