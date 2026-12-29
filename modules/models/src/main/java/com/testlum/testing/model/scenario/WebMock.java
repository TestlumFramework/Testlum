
package com.testlum.testing.model.scenario;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlAttribute;
import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.XmlType;


/**
 * <p>Java class for webMock complex type.
 *
 * <p>The following schema fragment specifies the expected content contained within this class.
 *
 * <pre>
 * &lt;complexType name="webMock"&gt;
 *   &lt;complexContent&gt;
 *     &lt;extension base="{http://www.testlum.com/testing/model/scenario}abstractUiCommand"&gt;
 *       &lt;sequence&gt;
 *         &lt;element name="response" type="{http://www.testlum.com/testing/model/scenario}mockResponse"/&gt;
 *       &lt;/sequence&gt;
 *       &lt;attribute name="alias" use="required" type="{http://www.testlum.com/testing/model/scenario}aliasPattern" /&gt;
 *       &lt;attribute name="matchValue" type="{http://www.testlum.com/testing/model/scenario}nonEmptyString" /&gt;
 *     &lt;/extension&gt;
 *   &lt;/complexContent&gt;
 * &lt;/complexType&gt;
 * </pre>
 *
 *
 */
@XmlAccessorType(XmlAccessType.FIELD)
@XmlType(name = "webMock", propOrder = {
    "response"
})
public class WebMock
    extends AbstractUiCommand
{

    @XmlElement(required = true)
    protected MockResponse response;
    @XmlAttribute(name = "alias", required = true)
    protected String alias;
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
