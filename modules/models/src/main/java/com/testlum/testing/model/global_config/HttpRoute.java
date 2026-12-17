
package com.testlum.testing.model.global_config;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlAttribute;
import jakarta.xml.bind.annotation.XmlType;


/**
 * <p>Java class for httpRoute complex type</p>.
 * 
 * <p>The following schema fragment specifies the expected content contained within this class.</p>
 * 
 * <pre>
 * &lt;complexType name="httpRoute"&gt;
 *   &lt;complexContent&gt;
 *     &lt;extension base="{http://www.testlum.com/testing/model/global-config}route"&gt;
 *       &lt;sequence&gt;
 *         &lt;element name="matcher" type="{http://www.testlum.com/testing/model/global-config}matcher" minOccurs="0"/&gt;
 *       &lt;/sequence&gt;
 *       &lt;attribute name="method" type="{http://www.testlum.com/testing/model/global-config}httpMethod" /&gt;
 *       &lt;attribute name="path" use="required" type="{http://www.testlum.com/testing/model/global-config}routePath" /&gt;
 *     &lt;/extension&gt;
 *   &lt;/complexContent&gt;
 * &lt;/complexType&gt;
 * </pre>
 * 
 * 
 */
@XmlAccessorType(XmlAccessType.FIELD)
@XmlType(name = "httpRoute", propOrder = {
    "matcher"
})
public class HttpRoute
    extends Route
{

    protected Matcher matcher;
    @XmlAttribute(name = "method")
    protected HttpMethod method;
    @XmlAttribute(name = "path", required = true)
    protected String path;

    /**
     * Gets the value of the matcher property.
     * 
     * @return
     *     possible object is
     *     {@link Matcher }
     *     
     */
    public Matcher getMatcher() {
        return matcher;
    }

    /**
     * Sets the value of the matcher property.
     * 
     * @param value
     *     allowed object is
     *     {@link Matcher }
     *
     */
    public void setMatcher(Matcher value) {
        this.matcher = value;
    }

    /**
     * Gets the value of the method property.
     * 
     * @return
     *     possible object is
     *     {@link HttpMethod }
     *     
     */
    public HttpMethod getMethod() {
        return method;
    }

    /**
     * Sets the value of the method property.
     * 
     * @param value
     *     allowed object is
     *     {@link HttpMethod }
     *     
     */
    public void setMethod(HttpMethod value) {
        this.method = value;
    }

    /**
     * Gets the value of the path property.
     * 
     * @return
     *     possible object is
     *     {@link String }
     *     
     */
    public String getPath() {
        return path;
    }

    /**
     * Sets the value of the path property.
     * 
     * @param value
     *     allowed object is
     *     {@link String }
     *     
     */
    public void setPath(String value) {
        this.path = value;
    }

}
