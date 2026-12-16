package com.mcafee.mis.aasdk.common.http

//import groovy.xml.StreamingMarkupBuilder
import java.nio.charset.Charset
import java.util.Map.Entry
import net.sf.json.JSON
import net.sf.json.JSONArray
import net.sf.json.JSONObject
import net.sf.json.groovy.JsonGroovyBuilder
import org.apache.http.HttpEntity
import org.apache.http.NameValuePair
import org.apache.http.client.entity.UrlEncodedFormEntity
import org.apache.http.entity.InputStreamEntity
import org.apache.http.entity.StringEntity
import org.apache.http.message.BasicNameValuePair
import org.codehaus.groovy.runtime.DefaultGroovyMethods
import org.codehaus.groovy.runtime.MethodClosure

public class EncoderRegistry implements Iterable<Entry<String, Closure>> {
    Charset charset = Charset.defaultCharset()
    private Map<String, Closure> registeredEncoders = this.buildDefaultEncoderMap()

    public EncoderRegistry() {
    }

    public void setCharset(String charset) {
        this.charset = Charset.forName(charset)
    }

    public InputStreamEntity encodeStream(Object data, Object contentType) throws UnsupportedEncodingException {
        InputStreamEntity entity = null
        if (data instanceof ByteArrayInputStream) {
            ByteArrayInputStream inputStream = (ByteArrayInputStream)data
            entity = new InputStreamEntity(inputStream, (long)inputStream.available())
        } else if (data instanceof InputStream) {
            entity = new InputStreamEntity((InputStream)data, -1L)
        } else if (data instanceof byte[]) {
            byte[] out = (byte[])((byte[])data)
            entity = new InputStreamEntity(new ByteArrayInputStream(out), (long)out.length)
        } else {
            ByteArrayOutputStream out
            if (data instanceof ByteArrayOutputStream) {
                out = (ByteArrayOutputStream)data
                entity = new InputStreamEntity(new ByteArrayInputStream(out.toByteArray()), (long)out.size())
            } else if (data instanceof Closure) {
                out = new ByteArrayOutputStream()
                ((Closure)data).call(out)
                entity = new InputStreamEntity(new ByteArrayInputStream(out.toByteArray()), (long)out.size())
            }
        }

        if (entity == null) {
            throw new IllegalArgumentException("Don't know how to encode " + data + " as a byte stream")
        } else {
            if (contentType == null) {
                contentType = ContentType.BINARY
            }

            entity.setContentType(contentType.toString())
            return entity
        }
    }

    public HttpEntity encodeText(Object data, Object contentType) throws IOException {
        StringWriter out
        if (data instanceof Closure) {
            out = new StringWriter()
            PrintWriter writer = new PrintWriter(out)
            ((Closure)data).call(writer)
            writer.close()
            out.flush()
            data = out
        } else if (data instanceof Writable) {
            out = new StringWriter()
            ((Writable)data).writeTo(out)
            out.flush()
            data = out
        } else if (data instanceof Reader && !(data instanceof BufferedReader)) {
            data = new BufferedReader((Reader)data)
        }

        if (data instanceof BufferedReader) {
            out = new StringWriter()
            DefaultGroovyMethods.leftShift(out, (BufferedReader)data)
            data = out
        }

        if (contentType == null) {
            contentType = ContentType.TEXT
        }

        return this.createEntity(contentType, data.toString())
    }

    public UrlEncodedFormEntity encodeForm(Map<?, ?> params) throws UnsupportedEncodingException {
        return this.encodeForm((Map)params, (Object)null)
    }

    public UrlEncodedFormEntity encodeForm(Map<?, ?> params, Object contentType) throws UnsupportedEncodingException {
        List<NameValuePair> paramList = new ArrayList()
        Iterator i$ = params.keySet().iterator()

        while(true) {
            while(i$.hasNext()) {
                Object key = i$.next()
                Object val = params.get(key)
                if (val instanceof List) {
                    i$ = ((List)val).iterator()

                    while(i$.hasNext()) {
                        Object subVal = i$.next()
                        paramList.add(new BasicNameValuePair(key.toString(), subVal == null ? "" : subVal.toString()))
                    }
                } else {
                    paramList.add(new BasicNameValuePair(key.toString(), val == null ? "" : val.toString()))
                }
            }

            UrlEncodedFormEntity e = new UrlEncodedFormEntity(paramList, this.charset.name())
            if (contentType != null) {
                e.setContentType(contentType.toString())
            }

            return e
        }
    }

    public HttpEntity encodeForm(String formData, Object contentType) throws UnsupportedEncodingException {
        if (contentType == null) {
            contentType = ContentType.URLENC
        }

        return this.createEntity(contentType, formData)
    }

    public HttpEntity encodeXML(Object xml, Object contentType) throws UnsupportedEncodingException {
        //This class requires groovy 3.0.*, uncomment when AASDK has been upgraded
//        if (xml instanceof Closure) {
//            StreamingMarkupBuilder smb = new StreamingMarkupBuilder()
//            xml = smb.bind(xml)
//        }
//
//        if (contentType == null) {
//            contentType = ContentType.XML
//        }
//
//        return this.createEntity(contentType, xml.toString())

        return null
    }

    public HttpEntity encodeJSON(Object model, Object contentType) throws UnsupportedEncodingException {
        Object json
        if (model instanceof Map) {
            json = new JSONObject()
            ((JSONObject)json).putAll((Map)model)
        } else if (model instanceof Collection) {
            json = new JSONArray()
            ((JSONArray)json).addAll((Collection)model)
        } else if (model instanceof Closure) {
            Closure closure = (Closure)model
            closure.setDelegate(new JsonGroovyBuilder())
            json = (JSON)closure.call()
        } else if (!(model instanceof String) && !(model instanceof GString)) {
            json = JSONObject.fromObject(model)
        } else {
            json = model
        }

        if (contentType == null) {
            contentType = ContentType.JSON
        }

        return this.createEntity(contentType, json.toString())
    }

    protected StringEntity createEntity(Object ct, String data) throws UnsupportedEncodingException {
        StringEntity entity = new StringEntity(data, this.charset.toString())
        entity.setContentType(ct.toString())
        return entity
    }

    protected Map<String, Closure> buildDefaultEncoderMap() {
        Map<String, Closure> encoders = new HashMap()
        encoders.put(ContentType.BINARY.toString(), new MethodClosure(this, "encodeStream"))
        encoders.put(ContentType.TEXT.toString(), new MethodClosure(this, "encodeText"))
        encoders.put(ContentType.URLENC.toString(), new MethodClosure(this, "encodeForm"))
        Closure encClosure = new MethodClosure(this, "encodeXML")
        String[] arr$ = ContentType.XML.getContentTypeStrings()
        int len$ = arr$.length

        int i$
        String ct
        for(i$ = 0; i$ < len$; ++i$) {
            ct = arr$[i$]
            encoders.put(ct, encClosure)
        }

        encoders.put(ContentType.HTML.toString(), encClosure)
        encClosure = new MethodClosure(this, "encodeJSON")
        arr$ = ContentType.JSON.getContentTypeStrings()
        len$ = arr$.length

        for(i$ = 0; i$ < len$; ++i$) {
            ct = arr$[i$]
            encoders.put(ct, encClosure)
        }

        return encoders
    }

    public Closure getEncoder(Object contentType) {
        String ct = contentType.toString()
        int idx = ct.indexOf(59)
        if (idx > 0) {
            ct = ct.substring(0, idx)
        }

        return (Closure)this.registeredEncoders.get(ct)
    }

    public void addEncoder(Object contentType, Closure value) {
        if (contentType instanceof ContentType) {
            String[] arr$ = ((ContentType)contentType).getContentTypeStrings()
            int len$ = arr$.length

            for(int i$ = 0; i$ < len$; ++i$) {
                String ct = arr$[i$]
                this.registeredEncoders.put(ct, value)
            }
        } else {
            this.registeredEncoders.put(contentType.toString(), value)
        }

    }

    public Closure propertyMissing(Object key) {
        return getEncoder(key)
    }

    public void propertyMissing(Object key, Closure value) {
        addEncoder(key, value)
    }

    public Iterator<Entry<String, Closure>> iterator() {
        return this.registeredEncoders.entrySet().iterator()
    }
}
