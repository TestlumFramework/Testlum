
package com.testlum.testing.model.scenario;

import java.util.ArrayList;
import java.util.List;
import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlAttribute;
import jakarta.xml.bind.annotation.XmlType;


/**
 * <p>Java class for mockResponse complex type.
 *
 * <p>The following schema fragment specifies the expected content contained within this class.
 *
 * <pre>
 * &lt;complexType name="mockResponse"&gt;
 *   &lt;complexContent&gt;
 *     &lt;restriction base="{http://www.w3.org/2001/XMLSchema}anyType"&gt;
 *       &lt;sequence&gt;
 *         &lt;element name="header" type="{http://www.testlum.com/testing/model/scenario}mockHeader" maxOccurs="unbounded" minOccurs="0"/&gt;
 *         &lt;element name="body" type="{http://www.w3.org/2001/XMLSchema}string" minOccurs="0"/&gt;
 *       &lt;/sequence&gt;
 *       &lt;attribute name="status" type="{http://www.testlum.com/testing/model/scenario}codePattern" default="200" /&gt;
 *       &lt;attribute name="file" type="{http://www.testlum.com/testing/model/scenario}nonEmptyString" /&gt;
 *     &lt;/restriction&gt;
 *   &lt;/complexContent&gt;
 * &lt;/complexType&gt;
 * </pre>
 *
 *
 */
@XmlAccessorType(XmlAccessType.FIELD)
@XmlType(name = "mockResponse", propOrder = {
    "header",
    "body"
})
public class MockResponse {

    protected List<MockHeader> header;
    protected String body;
    @XmlAttribute(name = "status")
    protected Integer status;
    @XmlAttribute(name = "file")
    protected String file;

    /**
     * Gets the value of the header property.
     *
     * <p>
     * This accessor method returns a reference to the live list,
     * not a snapshot. Therefore any modification you make to the
     * returned list will be present inside the Jakarta XML Binding object.
     * This is why there is not a <CODE>set</CODE> method for the header property.
     *
     * <p>
     * Objects of the following type(s) are allowed in the list
     * {@link MockHeader }
     *
     *
     */
    public List<MockHeader> getHeader() {
        if (header == null) {
            header = new ArrayList<MockHeader>();
        }
        return this.header;
    }

    /**
     * Gets the value of the body property.
     *
     * @return
     *     possible object is
     *     {@link String }
     *
     */
    public String getBody() {
        return body;
    }

    /**
     * Sets the value of the body property.
     *
     * @param value
     *     allowed object is
     *     {@link String }
     *
     */
    public void setBody(String value) {
        this.body = value;
    }

    /**
     * Gets the value of the status property.
     *
     * @return
     *     possible object is
     *     {@link Integer }
     *
     */
    public int getStatus() {
        if (status == null) {
            return  200;
        } else {
            return status;
        }
    }

    /**
     * Sets the value of the status property.
     *
     * @param value
     *     allowed object is
     *     {@link Integer }
     *
     */
    public void setStatus(Integer value) {
        this.status = value;
    }

    /**
     * Gets the value of the file property.
     *
     * @return
     *     possible object is
     *     {@link String }
     *
     */
    public String getFile() {
        return file;
    }

    /**
     * Sets the value of the file property.
     *
     * @param value
     *     allowed object is
     *     {@link String }
     *
     */
    public void setFile(String value) {
        this.file = value;
    }

}
