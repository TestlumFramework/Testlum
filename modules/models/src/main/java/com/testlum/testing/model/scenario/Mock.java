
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
 *         &lt;element name="response" type="{http://www.testlum.com/testing/model/scenario}mockResponse"/&gt;
 *       &lt;/sequence&gt;
 *       &lt;attribute name="alias" use="required" type="{http://www.testlum.com/testing/model/scenario}aliasPattern" /&gt;
 *       &lt;attribute name="method"&gt;
 *         &lt;simpleType&gt;
 *           &lt;restriction base="{http://www.w3.org/2001/XMLSchema}string"&gt;
 *             &lt;enumeration value="GET"/&gt;
 *             &lt;enumeration value="POST"/&gt;
 *             &lt;enumeration value="PUT"/&gt;
 *             &lt;enumeration value="PATCH"/&gt;
 *             &lt;enumeration value="DELETE"/&gt;
 *             &lt;enumeration value="HEAD"/&gt;
 *             &lt;enumeration value="OPTIONS"/&gt;
 *             &lt;enumeration value="TRACE"/&gt;
 *           &lt;/restriction&gt;
 *         &lt;/simpleType&gt;
 *       &lt;/attribute&gt;
 *       &lt;attribute name="matchValue" type="{http://www.testlum.com/testing/model/scenario}nonEmptyString" /&gt;
 *     &lt;/extension&gt;
 *   &lt;/complexContent&gt;
 * &lt;/complexType&gt;
 * </pre>
 *
 *
 */
@XmlAccessorType(XmlAccessType.FIELD)
@XmlType(name = "mock", propOrder = {
    "response"
})
public class Mock
    extends AbstractCommand
{

    @XmlElement(required = true)
    protected MockResponse response;
    @XmlAttribute(name = "alias", required = true)
    protected String alias;
    @XmlAttribute(name = "method")
    protected String method;
    @XmlAttribute(name = "matchValue")
    protected String matchValue;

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

    /**
     * Gets the value of the method property.
     *
     * @return
     *     possible object is
     *     {@link String }
     *
     */
    public String getMethod() {
        return method;
    }

    /**
     * Sets the value of the method property.
     *
     * @param value
     *     allowed object is
     *     {@link String }
     *
     */
    public void setMethod(String value) {
        this.method = value;
    }

    /**
     * Gets the value of the matchValue property.
     *
     * @return
     *     possible object is
     *     {@link String }
     *
     */
    public String getMatchValue() {
        return matchValue;
    }

    /**
     * Sets the value of the matchValue property.
     *
     * @param value
     *     allowed object is
     *     {@link String }
     *
     */
    public void setMatchValue(String value) {
        this.matchValue = value;
    }

}
