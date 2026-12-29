
package com.testlum.testing.model.global_config;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlRootElement;
import jakarta.xml.bind.annotation.XmlType;


/**
 * <p>Java class for anonymous complex type</p>.
 * 
 * <p>The following schema fragment specifies the expected content contained within this class.</p>
 * 
 * <pre>
 * &lt;complexType&gt;
 *   &lt;complexContent&gt;
 *     &lt;restriction base="{http://www.w3.org/2001/XMLSchema}anyType"&gt;
 *       &lt;all&gt;
 *         &lt;element name="http" type="{http://www.testlum.com/testing/model/global-config}httpRoutes" minOccurs="0"/&gt;
 *         &lt;element name="web" type="{http://www.testlum.com/testing/model/global-config}webRoutes" minOccurs="0"/&gt;
 *       &lt;/all&gt;
 *     &lt;/restriction&gt;
 *   &lt;/complexContent&gt;
 * &lt;/complexType&gt;
 * </pre>
 * 
 */
@XmlAccessorType(XmlAccessType.FIELD)
@XmlType(name = "", propOrder = {

})
@XmlRootElement(name = "routes")
public class Routes {

    protected HttpRoutes http;
    protected WebRoutes web;

    /**
     * Gets the value of the http property.
     * 
     * @return
     *     possible object is
     *     {@link HttpRoutes }
     *     
     */
    public HttpRoutes getHttp() {
        return http;
    }

    /**
     * Sets the value of the http property.
     * 
     * @param value
     *     allowed object is
     *     {@link HttpRoutes }
     *     
     */
    public void setHttp(HttpRoutes value) {
        this.http = value;
    }

    /**
     * Gets the value of the web property.
     * 
     * @return
     *     possible object is
     *     {@link WebRoutes }
     *     
     */
    public WebRoutes getWeb() {
        return web;
    }

    /**
     * Sets the value of the web property.
     * 
     * @param value
     *     allowed object is
     *     {@link WebRoutes }
     *     
     */
    public void setWeb(WebRoutes value) {
        this.web = value;
    }

}
