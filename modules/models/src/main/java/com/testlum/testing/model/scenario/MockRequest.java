
package com.testlum.testing.model.scenario;

import java.util.ArrayList;
import java.util.List;
import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlAttribute;
import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.XmlElements;
import jakarta.xml.bind.annotation.XmlType;


/**
 * <p>Java class for mockRequest complex type.
 *
 * <p>The following schema fragment specifies the expected content contained within this class.
 *
 * <pre>
 * &lt;complexType name="mockRequest"&gt;
 *   &lt;complexContent&gt;
 *     &lt;restriction base="{http://www.w3.org/2001/XMLSchema}anyType"&gt;
 *       &lt;choice maxOccurs="unbounded" minOccurs="0"&gt;
 *         &lt;element name="header" type="{http://www.testlum.com/testing/model/scenario}mockHeader"/&gt;
 *         &lt;element name="queryParam" type="{http://www.testlum.com/testing/model/scenario}mockQueryParam"/&gt;
 *         &lt;element name="bodyKey" type="{http://www.testlum.com/testing/model/scenario}mockBodyKey"/&gt;
 *       &lt;/choice&gt;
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
 *       &lt;attribute name="path" type="{http://www.testlum.com/testing/model/scenario}nonEmptyString" /&gt;
 *     &lt;/restriction&gt;
 *   &lt;/complexContent&gt;
 * &lt;/complexType&gt;
 * </pre>
 *
 *
 */
@XmlAccessorType(XmlAccessType.FIELD)
@XmlType(name = "mockRequest", propOrder = {
    "headerOrQueryParamOrBodyKey"
})
public class MockRequest {

    @XmlElements({
        @XmlElement(name = "header", type = MockHeader.class),
        @XmlElement(name = "queryParam", type = MockQueryParam.class),
        @XmlElement(name = "bodyKey", type = MockBodyKey.class)
    })
    protected List<Object> headerOrQueryParamOrBodyKey;
    @XmlAttribute(name = "method")
    protected String method;
    @XmlAttribute(name = "path")
    protected String path;

    /**
     * Gets the value of the headerOrQueryParamOrBodyKey property.
     *
     * <p>
     * This accessor method returns a reference to the live list,
     * not a snapshot. Therefore any modification you make to the
     * returned list will be present inside the Jakarta XML Binding object.
     * This is why there is not a <CODE>set</CODE> method for the headerOrQueryParamOrBodyKey property.
     *
     * <p>
     * Objects of the following type(s) are allowed in the list
     * {@link MockHeader }
     * {@link MockQueryParam }
     * {@link MockBodyKey }
     *
     *
     */
    public List<Object> getHeaderOrQueryParamOrBodyKey() {
        if (headerOrQueryParamOrBodyKey == null) {
            headerOrQueryParamOrBodyKey = new ArrayList<Object>();
        }
        return this.headerOrQueryParamOrBodyKey;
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
