@param String entityType
@param long id
@param String cssClass = ""
<%-- the image of the event / activity, else the default one; an <img> (an <object> is refused by the
     Content-Security-Policy `object-src 'none'`, see `SecurityConfiguration`) --%>
<img src="https://montrealjug.github.io/billetterie/img/${entityType}/${id}.png"
     onerror="this.onerror = null; this.src = 'https://montrealjug.github.io/billetterie/img/${entityType}/default.png';"
     alt="${entityType} image"
     loading="lazy"
     class="${cssClass}"
/>
