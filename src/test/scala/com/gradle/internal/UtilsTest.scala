package com.gradle.internal

import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers
import org.scalatest.prop.TableDrivenPropertyChecks

import java.net.URI

class UtilsTest extends AnyFlatSpec with Matchers with TableDrivenPropertyChecks {

  "Utils" should "construct a repo URI from a git URL" in {
    forEvery(webRepoUriArgumentsTable) { (repositoryUri, expectedWebRepoUri) =>
      assertResult(Some(URI.create(expectedWebRepoUri)))(Utils.toWebRepoUri(repositoryUri))
    }
  }

  // The web repo URI becomes the 'GitHub source' / 'GitLab source' link in the Build Scan, so it must never contain
  // credentials from the git remote URL. Every remote below embeds the string 'SECRET' in the credentials.
  "Utils" should "never expose credentials in the repo URI" in {
    forEvery(credentialsInRemoteUrlTable) { (_, remoteUrl, expectedWebRepoUri) =>
      val webRepoUri = Utils.toWebRepoUri(remoteUrl).map(_.toString)
      assertResult(expectedWebRepoUri)(webRepoUri)
      webRepoUri.foreach(_ should not include "SECRET")
    }
  }

  "Utils" should "Redact URL-encoded characters in userinfo of URLs" in {
    forEvery(userInfoTable) { (uri, redactedUri) =>
      assertResult(Option(redactedUri))(Utils.redactUserInfo(uri))
    }
  }

  private lazy val webRepoUriArgumentsTable = {
    val rows = for (host <- hosts; repo <- repos) yield (replaceHost(repo._1, host), replaceHost(repo._2, host))
    Table(
      ("remote repository", "expected resolved repository"),
      rows: _*
    )
  }

  private def replaceHost(repo: String, host: String): String = String.format(repo, host)

  private val hosts = Table(
    "host",
    "github",
    "gitlab"
  )

  private val repos = Table(
    ("remote repository", "expected resolved repository"),
    ("https://%s.com/acme-inc/my-project", "https://%s.com/acme-inc/my-project"),
    ("https://%s.com:443/acme-inc/my-project", "https://%s.com/acme-inc/my-project"),
    ("http://%s.com/acme-inc/my-project", "https://%s.com/acme-inc/my-project"),
    ("https://user:secret@%s.com/acme-inc/my-project", "https://%s.com/acme-inc/my-project"),
    ("https://user:secret%%1Fpassword@%s.com/acme-inc/my-project", "https://%s.com/acme-inc/my-project"),
    ("ssh://git@%s.com/acme-inc/my-project.git", "https://%s.com/acme-inc/my-project"),
    ("ssh://git@%s.com:22/acme-inc/my-project.git", "https://%s.com/acme-inc/my-project"),
    ("git://%s.com/acme-inc/my-project.git", "https://%s.com/acme-inc/my-project"),
    ("git@%s.com/acme-inc/my-project.git", "https://%s.com/acme-inc/my-project"),
    ("git@%s.com:acme-inc/my-project.git", "https://%s.com/acme-inc/my-project"),
    ("git@%s.com:/acme-inc/my-project.git", "https://%s.com/acme-inc/my-project"),
    // Enterprise repos
    ("https://%s.acme.com/acme-inc/my-project", "https://%s.acme.com/acme-inc/my-project"),
    ("git@%s.acme.com/acme-inc/my-project.git", "https://%s.acme.com/acme-inc/my-project")
  )

  private val credentialsInRemoteUrlTable = Table(
    ("scenario", "remote repository", "expected resolved repository"),
    (
      "No link when the host is not recognizable as GitLab but the username is",
      "https://gitlab-ci-token:glcbt-SECRET@scm.acme.internal/acme-inc/my-project.git",
      None
    ),
    (
      "Link excludes the userinfo when it is only a token",
      "https://ghp_SECRET@github.com/acme-inc/my-project.git",
      Some("https://github.com/acme-inc/my-project")
    ),
    (
      "No link when the host is not recognizable as GitHub but the username is",
      "https://github-bot:SECRET@scm.acme.internal/acme-inc/my-project.git",
      None
    ),
    (
      "No link when the password contains an unencoded '/'",
      "https://gitlab-ci-token:SEC/RET@scm.acme.internal/acme-inc/my-project.git",
      None
    ),
    (
      "No link when the password contains a malformed percent escape",
      "https://user:SECRET%1password@github.com/acme-inc/my-project.git",
      None
    ),
    (
      "No link when the password contains an unencoded '/' after leading digits",
      "https://github-bot:1234/SECRET@scm.acme.internal/acme-inc/my-project.git",
      None
    ),
    (
      "No link when the password starts with an unencoded '/'",
      "https://github-bot:/SECRET@scm.acme.internal/acme-inc/my-project.git",
      None
    ),
    (
      "No link when the username and password are separated by '/' instead of ':'",
      "https://github-bot/SECRET@scm.acme.internal/acme-inc/my-project.git",
      None
    ),
    (
      "Link uses HTTPS and excludes the userinfo when the remote uses HTTP",
      "http://user:SECRET@gitlab.acme.com/acme-inc/my-project.git",
      Some("https://gitlab.acme.com/acme-inc/my-project")
    )
  )

  private val userInfoTable = Table(
    ("url", "expected redacted url"),
    ("https://user:password@acme.com/acme-inc/my-project", "https://******@acme.com/acme-inc/my-project"),
    ("https://user%1Fname:password@acme.com/acme-inc/my-project", "https://******@acme.com/acme-inc/my-project"),
    ("https://user:secret%1Fpassword@acme.com/acme-inc/my-project", "https://******@acme.com/acme-inc/my-project"),
    ("https://user:secret%1password@acme.com/acme-inc/my-project", null),
    ("http-gitlab:acme-inc/my-project.git", null),
    ("https://ghp_SECRET@github.com/acme-inc/my-project.git", "https://******@github.com/acme-inc/my-project.git"),
    (
      "git@github.com:gradle/common-custom-user-data-gradle-plugin.git",
      "git@github.com:gradle/common-custom-user-data-gradle-plugin.git"
    )
  )

}
