@param String entityType
@param long id
@param String cssClass = ""
<%-- an image chosen by an admin (https), instead of the one of the site --%>
@param String imageUrl = null
<%-- the image of the event / activity, else the default one; an <img> (an <object> is refused by the
     Content-Security-Policy `object-src 'none'`, see `SecurityConfiguration`) --%>
<img src="${imageUrl != null ? imageUrl : "https://montrealjug.github.io/billetterie/img/" + entityType + "/" + id + ".png"}"
     onerror="this.onerror = null; this.src = 'https://montrealjug.github.io/billetterie/img/${entityType}/default.png';"
     alt="${entityType} image"
     loading="lazy"
     class="${cssClass}"
/>
