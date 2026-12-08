package org.escola.rest;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;

import javax.ws.rs.GET;
import javax.ws.rs.Path;
import javax.ws.rs.QueryParam;
import javax.ws.rs.core.CacheControl;
import javax.ws.rs.core.Response;

import br.com.aaf.base.base.Constantes;

@Path("/whatsapp")
public class WhatsAppMidiaResource {

	@GET
	@Path("/midia")
	public Response getMidia(@QueryParam("fileName") String fileName) {
		if (fileName == null || fileName.trim().isEmpty()) {
			return Response.status(Response.Status.BAD_REQUEST).build();
		}

		HttpURLConnection conn = null;
		try {
			String url = Constantes.URL + Constantes.getMedia + "?fileName=" + URLEncoder.encode(fileName, "UTF-8");
			conn = (HttpURLConnection) new URL(url).openConnection();
			conn.setRequestMethod("GET");
			conn.setRequestProperty("Authorization", Constantes.TOKEN);
			conn.setConnectTimeout(10000);
			conn.setReadTimeout(15000);

			int status = conn.getResponseCode();
			if (status != 200) {
				return Response.status(Response.Status.NOT_FOUND)
						.entity("Mídia indisponível.")
						.build();
			}

			String mimetype = conn.getContentType();
			ByteArrayOutputStream buffer = new ByteArrayOutputStream();
			try (InputStream in = conn.getInputStream()) {
				byte[] chunk = new byte[8192];
				int lidos;
				while ((lidos = in.read(chunk)) != -1) {
					buffer.write(chunk, 0, lidos);
				}
			}

			CacheControl cc = new CacheControl();
			cc.setMaxAge(86400);
			cc.setPrivate(true);

			return Response.ok(buffer.toByteArray())
					.type(mimetype != null ? mimetype : "application/octet-stream")
					.cacheControl(cc)
					.build();
		} catch (Exception e) {
			e.printStackTrace();
			return Response.status(Response.Status.INTERNAL_SERVER_ERROR).build();
		} finally {
			if (conn != null) {
				conn.disconnect();
			}
		}
	}
}
