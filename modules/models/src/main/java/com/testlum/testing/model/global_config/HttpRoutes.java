
package com.testlum.testing.model.global_config;

import java.util.ArrayList;
import java.util.List;
import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.XmlType;


/**
 * <p>Java class for httpRoutes complex type</p>.
 * 
 * <p>The following schema fragment specifies the expected content contained within this class.</p>
 * 
 * <pre>
 * &lt;complexType name="httpRoutes"&gt;
 *   &lt;complexContent&gt;
 *     &lt;restriction base="{http://www.w3.org/2001/XMLSchema}anyType"&gt;
 *       &lt;sequence&gt;
 *         &lt;element name="route" type="{http://www.testlum.com/testing/model/global-config}httpRoute" maxOccurs="unbounded"/&gt;
 *       &lt;/sequence&gt;
 *     &lt;/restriction&gt;
 *   &lt;/complexContent&gt;
 * &lt;/complexType&gt;
 * &lt;/pre&gt;
 * 
 */
@XmlAccessorType(XmlAccessType.FIELD)
@XmlType(name = "httpRoutes", propOrder = {
    "route"
})
public class HttpRoutes {

    @XmlElement(required = true)
    protected List<HttpRoute> route;

    /**
     * Gets the value of the route property.
     *
     * @return
     *     The value of the route property.
     */
    public List<HttpRoute> getRoute() {
        if (route == null) {
            route = new ArrayList<>();
        }
        return this.route;
    }

}
