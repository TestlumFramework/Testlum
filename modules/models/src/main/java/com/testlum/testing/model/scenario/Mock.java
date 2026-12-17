
package com.testlum.testing.model.scenario;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlAttribute;
import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.XmlType;


/**
 * <p>Java class for mock complex type.
 *
 * <p>The following schema fragment specifies the expected content contained within this class.
 *
 * <pre>
 * &lt;complexType name="mock"&gt;
 *   &lt;complexContent&gt;
 *     &lt;extension base="{http://www.testlum.com/testing/model/scenario}abstractCommand"&gt;
 *       &lt;sequence&gt;
 *         &lt;element name="request" type="{http://www.testlum.com/testing/model/scenario}mockRequest" minOccurs="0"/&gt;
 *         &lt;element name="response" type="{http://www.testlum.com/testing/model/scenario}mockResponse"/&gt;
 *       &lt;/sequence&gt;
 *       &lt;attribute name="alias" use="required" type="{http://www.testlum.com/testing/model/scenario}aliasPattern" /&gt;
 *     &lt;/extension&gt;
 *   &lt;/complexContent&gt;
 * &lt;/complexType&gt;
 * </pre>
 *
 *
 */
@XmlAccessorType(XmlAccessType.FIELD)
@XmlType(name = "mock", propOrder = {
    "request",
    "response"
})
public class Mock
    extends AbstractCommand
{

    protected MockRequest request;
    @XmlElement(required = true)
    protected MockResponse response;
    @XmlAttribute(name = "alias", required = true)
    protected String alias;

    /**
     * Gets the value of the request property.
     *
     * @return
     *     possible object is
     *     {@link MockRequest }
     *
     */
    public MockRequest getRequest() {
        return request;
    }

    /**
     * Sets the value of the request property.
     *
     * @param value
     *     allowed object is
     *     {@link MockRequest }
     *
     */
    public void setRequest(MockRequest value) {
        this.request = value;
    }

    /**
     * Gets the value of the response property.
     *
     * @return
     *     possible object is
     *     {@link MockResponse }
     *
     */
    public MockResponse getResponse() {
        return response;
    }

    /**
     * Sets the value of the response property.
     *
     * @param value
     *     allowed object is
     *     {@link MockResponse }
     *
     */
    public void setResponse(MockResponse value) {
        this.response = value;
    }

    /**
     * Gets the value of the alias property.
     *
     * @return
     *     possible object is
     *     {@link String }
     *
     */
    public String getAlias() {
        return alias;
    }

    /**
     * Sets the value of the alias property.
     *
     * @param value
     *     allowed object is
     *     {@link String }
     *
     */
    public void setAlias(String value) {
        this.alias = value;
    }

}
