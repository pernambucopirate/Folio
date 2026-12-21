"""Minimal Kotlin lexer for string literals."""
def scan(src):
    """Yield (start, end, kind, parts) for string literals; parts = list of ('t',text) / ('e',exprsrc, start,end)."""
    i=0; n=len(src); out=[]
    while i<n:
        c=src[i]
        if src.startswith('//',i):
            j=src.find('\n',i); i = n if j<0 else j; continue
        if src.startswith('/*',i):
            j=src.find('*/',i+2); i = n if j<0 else j+2; continue
        if c=="'":
            # char literal
            if src[i+1]=='\\':
                j=src.find("'",i+2)
            else:
                j=src.find("'",i+1)
            i=j+1; continue
        if c=='"':
            raw = src.startswith('"""',i)
            end, parts = read_string(src, i, raw)
            out.append((i,end,'raw' if raw else 'str',parts)); i=end; continue
        i+=1
    return out

def read_string(src, i, raw):
    n=len(src)
    j = i+3 if raw else i+1
    parts=[]; buf=[]
    while j<n:
        if raw and src.startswith('"""',j):
            # allow extra quotes
            k=j+3
            while k<n and src[k]=='"': k+=1
            if buf: parts.append(('t',''.join(buf)))
            return k, parts
        c=src[j]
        if not raw and c=='"':
            if buf: parts.append(('t',''.join(buf)))
            return j+1, parts
        if not raw and c=='\\':
            buf.append(src[j:j+2]); j+=2; continue
        if c=='$' and j+1<n and src[j+1]=='{':
            if buf: parts.append(('t',''.join(buf))); buf=[]
            k=skip_expr(src,j+2)
            parts.append(('e',src[j+2:k],j,k+1)); j=k+1; continue
        if c=='$' and j+1<n and (src[j+1].isalpha() or src[j+1]=='_'):
            if buf: parts.append(('t',''.join(buf))); buf=[]
            k=j+1
            while k<n and (src[k].isalnum() or src[k]=='_'): k+=1
            parts.append(('e',src[j+1:k],j,k)); j=k; continue
        buf.append(c); j+=1
    raise ValueError('unterminated string at %d'%i)

def skip_expr(src,j):
    depth=1; n=len(src)
    while j<n:
        c=src[j]
        if c=='"':
            raw=src.startswith('"""',j)
            j,_=read_string(src,j,raw); continue
        if c=="'":
            if src[j+1]=='\\': j=src.find("'",j+2)+1
            else: j=src.find("'",j+1)+1
            continue
        if c=='{': depth+=1
        elif c=='}':
            depth-=1
            if depth==0: return j
        j+=1
    raise ValueError('unterminated expr')

ESC={'n':'\n','t':'\t','r':'\r','"':'"',"'":"'",'\\':'\\','$':'$','b':'\b'}
def unescape(t):
    out=[];i=0
    while i<len(t):
        if t[i]=='\\' and i+1<len(t):
            c=t[i+1]
            if c=='u': out.append(chr(int(t[i+2:i+6],16))); i+=6; continue
            out.append(ESC.get(c,c)); i+=2; continue
        out.append(t[i]); i+=1
    return ''.join(out)
