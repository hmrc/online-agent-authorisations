/*
 * Copyright 2026 HM Revenue & Customs
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package uk.gov.hmrc.onlineagentauthorisations.controllers

import com.github.tomakehurst.wiremock.client.WireMock.*
import org.scalatest.concurrent.{IntegrationPatience, ScalaFutures}
import org.scalatest.matchers.must.Matchers
import org.scalatest.wordspec.AnyWordSpec
import org.scalatestplus.play.guice.GuiceOneServerPerSuite
import play.api.Application
import play.api.http.Status.*
import play.api.inject.guice.GuiceApplicationBuilder
import play.api.libs.json.{JsNull, JsObject, Json}
import play.api.libs.ws.{WSClient, WSResponse}
import play.api.libs.ws.JsonBodyWritables.writeableOf_JsValue
import uk.gov.hmrc.http.test.WireMockSupport

class AgentListsControllerISpec
  extends AnyWordSpec
    with Matchers
    with ScalaFutures
    with IntegrationPatience
    with WireMockSupport
    with GuiceOneServerPerSuite {

  override def fakeApplication(): Application =
    new GuiceApplicationBuilder()
      .configure(
        "microservice.services.auth.port"                             -> wireMockPort,
        "microservice.services.online-agent-authorisations-stub.port" -> wireMockPort,
        "features.stub-oaa-exb-enabled"                               -> true,
        "http-verbs.retries.enabled"                                  -> false
      )
      .build()

  private lazy val ws: WSClient = app.injector.instanceOf[WSClient]

  private lazy val countAgentListsUrl = s"http://localhost:$port/online-agent-authorisations/count-agent-lists"
  private val stubUrl                 = "/online-agent-authorisations-stub/count-agent-lists"

  private def authReturns(body: JsObject): Unit =
    wireMockServer.stubFor(post(urlEqualTo("/auth/authorise")).willReturn(okJson(body.toString)))

  private val agent = Json.obj(
    "internalId"          -> "internal-id",
    "optionalCredentials" -> Json.obj("providerId" -> "cred-id", "providerType" -> "GovernmentGateway"),
    "agentCode"           -> "AGENTCODE1"
  )

  private def countAgentLists(agentCode: String): WSResponse =
    ws.url(countAgentListsUrl)
      .withHttpHeaders("Authorization" -> "Bearer 123")
      .post(Json.obj("agentCode" -> agentCode))
      .futureValue

  "POST /online-agent-authorisations/count-agent-lists" should {

    "return 200 and the counts from the stub for a signed-in agent" in {
      authReturns(agent)
      wireMockServer.stubFor(
        post(urlEqualTo(stubUrl))
          .withRequestBody(equalToJson("""{ "agentCode": "AGENTCODE1" }"""))
          .willReturn(okJson("""{ "unsubmitted": 2, "submitted": 3 }"""))
      )

      val response = countAgentLists("AGENTCODE1")

      response.status mustBe OK
      response.json mustBe Json.obj("unsubmitted" -> 2, "submitted" -> 3)
    }

    "return 500 when the stub returns 500" in {
      authReturns(agent)
      wireMockServer.stubFor(post(urlEqualTo(stubUrl)).willReturn(aResponse().withStatus(INTERNAL_SERVER_ERROR)))

      countAgentLists("AGENTCODE1").status mustBe INTERNAL_SERVER_ERROR
    }

    "return 403 when the agent code is not the signed-in agent's" in {
      authReturns(agent)

      countAgentLists("SOMEONEELSE").status mustBe FORBIDDEN
      wireMockServer.verify(0, postRequestedFor(urlEqualTo(stubUrl)))
    }

    "return 403 when auth returns no agent code" in {
      authReturns(agent - "agentCode")

      countAgentLists("AGENTCODE1").status mustBe FORBIDDEN
    }

    "return 401 when there is no active session" in {
      wireMockServer.stubFor(
        post(urlEqualTo("/auth/authorise"))
          .willReturn(aResponse().withStatus(UNAUTHORIZED).withHeader("WWW-Authenticate", """MDTP detail="MissingBearerToken""""))
      )

      countAgentLists("AGENTCODE1").status mustBe UNAUTHORIZED
    }

    "return 403 when the user is not an agent" in {
      wireMockServer.stubFor(
        post(urlEqualTo("/auth/authorise"))
          .willReturn(aResponse().withStatus(UNAUTHORIZED).withHeader("WWW-Authenticate", """MDTP detail="UnsupportedAffinityGroup""""))
      )

      countAgentLists("AGENTCODE1").status mustBe FORBIDDEN
    }
  }

  "POST /online-agent-authorisations/get-items" should {

    lazy val getItemsUrl = s"http://localhost:$port/online-agent-authorisations/get-items"
    val stubGetItemsUrl  = "/online-agent-authorisations-stub/get-items"

    def getItems(agentId: String): WSResponse =
      ws.url(getItemsUrl)
        .withHttpHeaders("Authorization" -> "Bearer 123")
        .post(Json.obj("agentId" -> agentId, "status" -> 1, "startCount" -> 0, "incCount" -> 30))
        .futureValue

    "return 200 and the page from the stub for a signed-in agent" in {
      authReturns(agent)
      wireMockServer.stubFor(
        post(urlEqualTo(stubGetItemsUrl))
          .withRequestBody(equalToJson("""{ "agentId": "AGENTCODE1", "status": 1, "startCount": 0, "incCount": 30 }"""))
          .willReturn(okJson("""{ "totalItems": 2, "requests": [ { "authReqId": 42, "service": "SA", "status": 1 } ] }"""))
      )

      val response = getItems("AGENTCODE1")

      response.status mustBe OK
      (response.json \ "totalItems").as[Int] mustBe 2
    }

    "return 500 when the stub returns 500" in {
      authReturns(agent)
      wireMockServer.stubFor(post(urlEqualTo(stubGetItemsUrl)).willReturn(aResponse().withStatus(INTERNAL_SERVER_ERROR)))

      getItems("AGENTCODE1").status mustBe INTERNAL_SERVER_ERROR
    }

    "return 403 when the agent ID is not the signed-in agent's" in {
      authReturns(agent)

      getItems("SOMEONEELSE").status mustBe FORBIDDEN
      wireMockServer.verify(0, postRequestedFor(urlEqualTo(stubGetItemsUrl)))
    }
  }

  "POST /online-agent-authorisations/add-item" should {

    lazy val addItemUrl = s"http://localhost:$port/online-agent-authorisations/add-item"
    val stubAddItemUrl  = "/online-agent-authorisations-stub/add-item"

    def addItemBody(gwAgentId: String): JsObject = Json.obj(
      "irAgentRef"   -> "SA0001",
      "service"      -> "SA",
      "agentOwnRef"  -> "Joe SA",
      "status"       -> 1,
      "gwAgentId"    -> gwAgentId,
      "knownFacts"   -> "UTR^1897676568|NINO^|POSTCODE^TF3 4ER|ABROADSIGNAL^N|",
      "clientName"   -> "",
      "authCode"     -> "",
      "expiryDate"   -> JsNull,
      "tryCount"     -> 0,
      "batchId"      -> JsNull,
      "batchDate"    -> JsNull,
      "emailAddress" -> "test@example.com",
      "channel"      -> JsNull,
      "userId"       -> "cred-123"
    )

    def addItem(body: JsObject): WSResponse =
      ws.url(addItemUrl)
        .withHttpHeaders("Authorization" -> "Bearer 123")
        .post(body)
        .futureValue

    "return 200 and the new request's ID from the stub for a signed-in agent" in {
      authReturns(agent)
      wireMockServer.stubFor(
        post(urlEqualTo(stubAddItemUrl))
          .withRequestBody(equalToJson(addItemBody("AGENTCODE1").toString))
          .willReturn(okJson("""{ "authReqId": 42 }"""))
      )

      val response = addItem(addItemBody("AGENTCODE1"))

      response.status mustBe OK
      response.json mustBe Json.obj("authReqId" -> 42)
    }

    "return 200 and pass on -1 when the stub reports a duplicate" in {
      authReturns(agent)
      wireMockServer.stubFor(post(urlEqualTo(stubAddItemUrl)).willReturn(okJson("""{ "authReqId": -1 }""")))

      val response = addItem(addItemBody("AGENTCODE1"))

      response.status mustBe OK
      response.json mustBe Json.obj("authReqId" -> -1)
    }

    "return 500 when the stub returns 500" in {
      authReturns(agent)
      wireMockServer.stubFor(post(urlEqualTo(stubAddItemUrl)).willReturn(aResponse().withStatus(INTERNAL_SERVER_ERROR)))

      addItem(addItemBody("AGENTCODE1")).status mustBe INTERNAL_SERVER_ERROR
    }

    "return 403 when gwAgentId is not the signed-in agent's" in {
      authReturns(agent)

      addItem(addItemBody("SOMEONEELSE")).status mustBe FORBIDDEN
      wireMockServer.verify(0, postRequestedFor(urlEqualTo(stubAddItemUrl)))
    }

    "return 400 when the body is invalid" in {
      authReturns(agent)

      addItem(addItemBody("AGENTCODE1") - "knownFacts").status mustBe BAD_REQUEST
      wireMockServer.verify(0, postRequestedFor(urlEqualTo(stubAddItemUrl)))
    }
  }
}
