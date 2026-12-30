package com.gradle.internal

import java.io.{File, UnsupportedEncodingException}
import java.net.{URI, URLEncoder}
import java.nio.charset.StandardCharsets
import java.util.Properties
import scala.util.Try
import sbt.io.Using

object Utils {

  private[gradle] def appendIfMissing(string: String, suffix: Char): String = {
    if (string.nonEmpty && string.charAt(string.length - 1) == suffix) string
    else string + suffix
  }

  private[gradle] def urlEncode(str: String) = {
    try {
      val encodedUrl = URLEncoder.encode(str, StandardCharsets.UTF_8.name)
      Some(encodedUrl)
    } catch {
      case _: UnsupportedEncodingException => None
    }
  }

  /**
   * Construct a web repo URI such as <code>https://github.com/acme-inc/my-project</code> from a git remote URL.
   * Only the host and path of the remote are used, so the result never contains its userinfo or port.
   * <p>
   * None is returned if the remote cannot be parsed, has no host or path, has an <code>@</code> in its path, or its
   * host does not contain <code>github</code> or <code>gitlab</code>.
   */
  private[gradle] def toWebRepoUri(gitRepoUri: String): Option[URI] = {
    // scp-style remotes such as 'git@github.com:acme-inc/my-project.git' are not valid URIs
    val url = if (gitRepoUri.contains("://")) gitRepoUri else "ssh://" + gitRepoUri.replace(':', '/')
    for {
      uri <- Try(new URI(url)).toOption
      host <- Option(uri.getHost)
      path <- Option(uri.getPath)
      // An '@' in the path means the URL is malformed and the path may contain credentials
      if path.nonEmpty && !path.contains("@") && (host.contains("github") || host.contains("gitlab"))
      webRepoPath = path.replaceFirst("^/+", "/").stripSuffix(".git")
      webRepoUri <- Try(new URI("https", host, webRepoPath, null)).toOption
    } yield webRepoUri
  }

  private[gradle] def redactUserInfo(url: String): Option[String] =
    if (!url.startsWith("http")) Some(url) else Try(new URI(url)).toOption.map(redactUserInfo).map(_.toString)

  private def redactUserInfo(u: URI): URI =
    new URI(u.getScheme, redact(u.getUserInfo), u.getHost, u.getPort, u.getRawPath, u.getRawQuery, u.getRawFragment)

  private def redact(s: String) = if (s == null || s.isEmpty) null else "******"

  private[gradle] def readPropertiesFile(filename: String): Properties = {
    val properties = new Properties
    Using.fileInputStream(new File(filename))(properties.load)
    properties
  }

  private[gradle] def getProperty(properties: Properties, propertyName: String): Option[String] =
    Option(properties.getProperty(propertyName)).filter(_.nonEmpty)
}
