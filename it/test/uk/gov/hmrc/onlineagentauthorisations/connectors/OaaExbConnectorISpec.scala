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

package uk.gov.hmrc.onlineagentauthorisations.connectors

import com.fasterxml.jackson.core.JsonParseException
import com.github.tomakehurst.wiremock.client.WireMock.*
import com.github.tomakehurst.wiremock.http.Fault
import org.scalatest.concurrent.{IntegrationPatience, ScalaFutures}
import org.scalatest.freespec.AnyFreeSpec
import org.scalatest.matchers.must.Matchers
import org.scalatestplus.play.guice.GuiceOneAppPerSuite
import play.api.Application
import play.api.inject.guice.GuiceApplicationBuilder
import play.api.libs.json.{JsNull, JsValue, Json}
import uk.gov.hmrc.http.{HeaderCarrier, JsValidationException, UpstreamErrorResponse}
import uk.gov.hmrc.onlineagentauthorisations.models.{AddItemRequest, AddItemResponse, AgentListCounts, AuthRequestItem, GetItemsRequest, GetItemsResponse}
import uk.gov.hmrc.onlineagentauthorisations.utils.WireMockHelper

class OaaExbConnectorISpec
  extends AnyFreeSpec
    with Matchers
    with ScalaFutures
    with IntegrationPatience
    with GuiceOneAppPerSuite
    with WireMockHelper {

  implicit val hc: HeaderCarrier = HeaderCarrier()

  private def appConfig(stubEnabled: Boolean): Map[String, Any] = Map(
    "microservice.services.online-agent-authorisations-stub.protocol" -> "http",
    "microservice.services.online-agent-authorisations-stub.host"     -> "localhost",
    "microservice.services.online-agent-authorisations-stub.port"     -> server.port(),
    "microservice.services.oaa-exb.protocol"                          -> "http",
    "microservice.services.oaa-exb.host"                              -> "localhost",
    "microservice.services.oaa-exb.port"                              -> server.port(),
    "features.stub-oaa-exb-enabled"                                   -> stubEnabled,
    "http-verbs.retries.enabled"                                      -> false
  )

  // The server has started by the time the lazy app is built
  override def fakeApplication(): Application =
    new GuiceApplicationBuilder().configure(appConfig(stubEnabled = true)).build()

  private lazy val connector = app.injector.instanceOf[OaaExbConnector]

  private val stubUrl   = "/online-agent-authorisations-stub/count-agent-lists"
  private val oaaExbUrl = "/oaa-exb/count-agent-lists"

  private val testAgentCode = "AGENTCODE1"

  private def requestBody(agentCode: String): String = Json.obj("agentCode" -> agentCode).toString()

  private val validCountsJson: JsValue = Json.obj(
    "unsubmitted" -> 2,
    "submitted"   -> 3
  )

  private def stubCountAgentLists(status: Int, body: String, agentCode: String = testAgentCode, url: String = stubUrl): Unit =
    server.stubFor(
      post(urlPathEqualTo(url))
        .withRequestBody(equalToJson(requestBody(agentCode)))
        .willReturn(
          aResponse()
            .withStatus(status)
            .withHeader("Content-Type", "application/json")
            .withBody(body)
        )
    )

  "OaaExbConnector Integration Tests" - {

    "countAgentLists" - {

      "must return AgentListCounts when the stub returns 200 OK with valid JSON" in {
        stubCountAgentLists(200, validCountsJson.toString())

        val result = connector.countAgentLists(testAgentCode).futureValue

        result mustBe AgentListCounts(unsubmitted = 2, submitted = 3)

        server.verify(
          postRequestedFor(urlPathEqualTo(stubUrl))
            .withRequestBody(equalToJson(requestBody(testAgentCode)))
        )
      }

      "must return zero counts when the agent has no requests" in {
        stubCountAgentLists(200, Json.obj("unsubmitted" -> 0, "submitted" -> 0).toString(), agentCode = "NOREQUESTS")

        val result = connector.countAgentLists("NOREQUESTS").futureValue

        result mustBe AgentListCounts(unsubmitted = 0, submitted = 0)
      }

      "must call oaa-exb instead of the stub when stub-oaa-exb-enabled is false" in {
        stubCountAgentLists(200, validCountsJson.toString(), url = oaaExbUrl)

        val oaaExbApp = new GuiceApplicationBuilder().configure(appConfig(stubEnabled = false)).build()

        try {
          val result = oaaExbApp.injector.instanceOf[OaaExbConnector].countAgentLists(testAgentCode).futureValue

          result mustBe AgentListCounts(unsubmitted = 2, submitted = 3)

          server.verify(1, postRequestedFor(urlPathEqualTo(oaaExbUrl)))
          server.verify(0, postRequestedFor(urlPathEqualTo(stubUrl)))
        } finally {
          oaaExbApp.stop().futureValue
        }
      }

      "must throw UpstreamErrorResponse when the stub returns 400 Bad Request" in {
        stubCountAgentLists(400, "Invalid payload")

        val result = connector.countAgentLists(testAgentCode).failed.futureValue

        result mustBe an[UpstreamErrorResponse]
        result.asInstanceOf[UpstreamErrorResponse].statusCode mustBe 400

        server.verify(postRequestedFor(urlPathEqualTo(stubUrl)))
      }

      "must throw UpstreamErrorResponse when the stub returns 404 Not Found" in {
        stubCountAgentLists(404, "Not Found")

        val result = connector.countAgentLists(testAgentCode).failed.futureValue

        result mustBe an[UpstreamErrorResponse]
        result.asInstanceOf[UpstreamErrorResponse].statusCode mustBe 404
      }

      "must throw UpstreamErrorResponse when the stub returns 500 Internal Server Error" in {
        stubCountAgentLists(500, "Internal Server Error")

        val result = connector.countAgentLists(testAgentCode).failed.futureValue

        result mustBe an[UpstreamErrorResponse]
        result.asInstanceOf[UpstreamErrorResponse].statusCode mustBe 500

        server.verify(postRequestedFor(urlPathEqualTo(stubUrl)))
      }

      "must throw UpstreamErrorResponse when the stub returns 502 Bad Gateway" in {
        stubCountAgentLists(502, "Bad Gateway")

        val result = connector.countAgentLists(testAgentCode).failed.futureValue

        result mustBe an[UpstreamErrorResponse]
        result.asInstanceOf[UpstreamErrorResponse].statusCode mustBe 502
      }

      "must throw UpstreamErrorResponse when the stub returns 503 Service Unavailable" in {
        stubCountAgentLists(503, "Service Unavailable")

        val result = connector.countAgentLists(testAgentCode).failed.futureValue

        result mustBe an[UpstreamErrorResponse]
        result.asInstanceOf[UpstreamErrorResponse].statusCode mustBe 503
      }

      "must handle connection errors when the stub is unavailable" in {
        server.stubFor(
          post(urlPathEqualTo(stubUrl))
            .willReturn(aResponse().withFault(Fault.CONNECTION_RESET_BY_PEER))
        )

        val result = connector.countAgentLists(testAgentCode).failed.futureValue

        result mustBe a[Throwable]
      }

      "must handle a malformed JSON response" in {
        stubCountAgentLists(200, "{invalid json}")

        val result = connector.countAgentLists(testAgentCode).failed.futureValue

        result mustBe a[JsonParseException]
      }

      "must handle a JSON response with missing fields" in {
        stubCountAgentLists(200, Json.obj("unsubmitted" -> 2).toString())

        val result = connector.countAgentLists(testAgentCode).failed.futureValue

        result mustBe a[JsValidationException]
      }

      "must send the agent code as JSON" in {
        stubCountAgentLists(200, validCountsJson.toString())

        connector.countAgentLists(testAgentCode).futureValue

        server.verify(
          postRequestedFor(urlPathEqualTo(stubUrl))
            .withHeader("Content-Type", containing("application/json"))
            .withRequestBody(equalToJson(requestBody(testAgentCode)))
        )
      }

      "must make a POST request to the correct endpoint" in {
        stubCountAgentLists(200, validCountsJson.toString())

        connector.countAgentLists(testAgentCode).futureValue

        server.verify(1, postRequestedFor(urlPathEqualTo(stubUrl)))
      }

      "must not make multiple requests for a single call" in {
        stubCountAgentLists(200, validCountsJson.toString())

        connector.countAgentLists(testAgentCode).futureValue

        server.verify(1, postRequestedFor(urlPathEqualTo(stubUrl)))
        server.verify(0, getRequestedFor(anyUrl()))
      }
    }
  
    "getItems" - {

      val stubGetItemsUrl   = "/online-agent-authorisations-stub/get-items"
      val oaaExbGetItemsUrl = "/oaa-exb/get-items"
      val itemsRequest      = GetItemsRequest(testAgentCode, 1, 0, 30)
      val itemsRequestJson  = Json.obj("agentId" -> testAgentCode, "status" -> 1, "startCount" -> 0, "incCount" -> 30).toString()
      val pageJson          = Json.obj(
        "totalItems" -> 2,
        "requests"   -> Json.arr(Json.obj("authReqId" -> 42, "service" -> "SA", "status" -> 1))
      ).toString()

      def stubGetItems(status: Int, body: String, url: String = stubGetItemsUrl): Unit =
        server.stubFor(
          post(urlPathEqualTo(url))
            .withRequestBody(equalToJson(itemsRequestJson))
            .willReturn(aResponse().withStatus(status).withHeader("Content-Type", "application/json").withBody(body))
        )

      "must return the page when the stub returns 200 OK" in {
        stubGetItems(200, pageJson)

        connector.getItems(itemsRequest).futureValue mustBe GetItemsResponse(2, Seq(AuthRequestItem(42, "SA", 1)))

        server.verify(1, postRequestedFor(urlPathEqualTo(stubGetItemsUrl)).withRequestBody(equalToJson(itemsRequestJson)))
      }

      "must call oaa-exb instead of the stub when stub-oaa-exb-enabled is false" in {
        stubGetItems(200, pageJson, url = oaaExbGetItemsUrl)

        val oaaExbApp = new GuiceApplicationBuilder().configure(appConfig(stubEnabled = false)).build()

        try {
          oaaExbApp.injector.instanceOf[OaaExbConnector].getItems(itemsRequest).futureValue.totalItems mustBe 2

          server.verify(1, postRequestedFor(urlPathEqualTo(oaaExbGetItemsUrl)))
          server.verify(0, postRequestedFor(urlPathEqualTo(stubGetItemsUrl)))
        } finally {
          oaaExbApp.stop().futureValue
        }
      }

      "must throw UpstreamErrorResponse when the stub returns 500 Internal Server Error" in {
        stubGetItems(500, "Internal Server Error")

        val result = connector.getItems(itemsRequest).failed.futureValue

        result mustBe an[UpstreamErrorResponse]
        result.asInstanceOf[UpstreamErrorResponse].statusCode mustBe 500
      }

      "must throw UpstreamErrorResponse when the stub returns 503 Service Unavailable" in {
        stubGetItems(503, "Service Unavailable")

        val result = connector.getItems(itemsRequest).failed.futureValue

        result mustBe an[UpstreamErrorResponse]
        result.asInstanceOf[UpstreamErrorResponse].statusCode mustBe 503
      }

      "must handle a JSON response with missing fields" in {
        stubGetItems(200, Json.obj("requests" -> Json.arr()).toString())

        connector.getItems(itemsRequest).failed.futureValue mustBe a[JsValidationException]
      }
    }

    "addItem" - {

      val stubAddItemUrl   = "/online-agent-authorisations-stub/add-item"
      val oaaExbAddItemUrl = "/oaa-exb/add-item"
      val addItemRequest   = AddItemRequest(
        "SA0001", "SA", Some("Joe SA"), 1, testAgentCode, "UTR^1897676568|NINO^|POSTCODE^TF3 4ER|ABROADSIGNAL^N|",
        "", "", None, 0, None, None, Some("test@example.com"), None, "cred-123"
      )
      val addItemRequestJson = Json.obj(
        "irAgentRef"   -> "SA0001",
        "service"      -> "SA",
        "agentOwnRef"  -> "Joe SA",
        "status"       -> 1,
        "gwAgentId"    -> testAgentCode,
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
      ).toString()

      def stubAddItem(status: Int, body: String, url: String = stubAddItemUrl): Unit =
        server.stubFor(
          post(urlPathEqualTo(url))
            .withRequestBody(equalToJson(addItemRequestJson))
            .willReturn(aResponse().withStatus(status).withHeader("Content-Type", "application/json").withBody(body))
        )

      "must return the new request's ID when the stub returns 200 OK" in {
        stubAddItem(200, Json.obj("authReqId" -> 42).toString())

        connector.addItem(addItemRequest).futureValue mustBe AddItemResponse(42)

        server.verify(1, postRequestedFor(urlPathEqualTo(stubAddItemUrl)).withRequestBody(equalToJson(addItemRequestJson)))
      }

      "must return -1 when the stub reports a duplicate" in {
        stubAddItem(200, Json.obj("authReqId" -> -1).toString())

        connector.addItem(addItemRequest).futureValue mustBe AddItemResponse(-1)
      }

      "must call oaa-exb instead of the stub when stub-oaa-exb-enabled is false" in {
        stubAddItem(200, Json.obj("authReqId" -> 42).toString(), url = oaaExbAddItemUrl)

        val oaaExbApp = new GuiceApplicationBuilder().configure(appConfig(stubEnabled = false)).build()

        try {
          oaaExbApp.injector.instanceOf[OaaExbConnector].addItem(addItemRequest).futureValue mustBe AddItemResponse(42)

          server.verify(1, postRequestedFor(urlPathEqualTo(oaaExbAddItemUrl)))
          server.verify(0, postRequestedFor(urlPathEqualTo(stubAddItemUrl)))
        } finally {
          oaaExbApp.stop().futureValue
        }
      }

      "must throw UpstreamErrorResponse when the stub returns 500 Internal Server Error" in {
        stubAddItem(500, "Internal Server Error")

        val result = connector.addItem(addItemRequest).failed.futureValue

        result mustBe an[UpstreamErrorResponse]
        result.asInstanceOf[UpstreamErrorResponse].statusCode mustBe 500
      }

      "must handle a JSON response with missing fields" in {
        stubAddItem(200, Json.obj().toString())

        connector.addItem(addItemRequest).failed.futureValue mustBe a[JsValidationException]
      }
    }
  }
}
