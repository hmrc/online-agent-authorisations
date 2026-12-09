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

package uk.gov.hmrc.onlineagentauthorisations.models

import org.scalatest.matchers.must.Matchers
import org.scalatest.wordspec.AnyWordSpec
import play.api.libs.json.{JsError, JsNull, JsObject, Json}

class AddItemSpec extends AnyWordSpec with Matchers {

  private val request = AddItemRequest(
    irAgentRef = "SA0001",
    service = "SA",
    agentOwnRef = Some("Joe SA"),
    status = 1,
    gwAgentId = "V3264H",
    knownFacts = "UTR^1897676568|NINO^|POSTCODE^TF3 4ER|ABROADSIGNAL^N|",
    clientName = "",
    authCode = "",
    expiryDate = None,
    tryCount = 0,
    batchId = None,
    batchDate = None,
    emailAddress = Some("test@example.com"),
    channel = None,
    userId = "cred-123"
  )

  private val json = Json.parse(
    """{
      |  "irAgentRef": "SA0001",
      |  "service": "SA",
      |  "agentOwnRef": "Joe SA",
      |  "status": 1,
      |  "gwAgentId": "V3264H",
      |  "knownFacts": "UTR^1897676568|NINO^|POSTCODE^TF3 4ER|ABROADSIGNAL^N|",
      |  "clientName": "",
      |  "authCode": "",
      |  "expiryDate": null,
      |  "tryCount": 0,
      |  "batchId": null,
      |  "batchDate": null,
      |  "emailAddress": "test@example.com",
      |  "channel": null,
      |  "userId": "cred-123"
      |}""".stripMargin
  )

  "AddItemRequest (JSON)" should {
    "read and write the request" in {
      json.as[AddItemRequest] mustBe request
      Json.toJson(request) mustBe json
    }

    "write every empty optional field as an explicit null" in {
      val allEmpty = request.copy(agentOwnRef = None, emailAddress = None)
      val written  = Json.toJson(allEmpty).as[JsObject]

      written.keys must have size 15
      Seq("agentOwnRef", "expiryDate", "batchId", "batchDate", "emailAddress", "channel")
        .foreach(field => (written \ field).get mustBe JsNull)
    }

    "write every optional field when it has a value" in {
      val allSet = request.copy(
        expiryDate = Some("2026-12-31"),
        batchId = Some("B1"),
        batchDate = Some("2026-12-01"),
        channel = Some("WEB")
      )

      Json.toJson(allSet).as[AddItemRequest] mustBe allSet
      (Json.toJson(allSet) \ "channel").as[String] mustBe "WEB"
    }

    "read optional fields that are missing as None" in {
      val withoutOptionals = json.as[JsObject] - "agentOwnRef" - "emailAddress" - "expiryDate"

      withoutOptionals.as[AddItemRequest] mustBe request.copy(agentOwnRef = None, emailAddress = None)
    }

    "fail to read when a required field is missing" in {
      (json.as[JsObject] - "gwAgentId").validate[AddItemRequest] mustBe a[JsError]
      (json.as[JsObject] - "knownFacts").validate[AddItemRequest] mustBe a[JsError]
    }
  }

  "AddItemResponse (JSON)" should {
    "read and write the new request's ID" in {
      Json.obj("authReqId" -> 42).as[AddItemResponse] mustBe AddItemResponse(42)
      Json.toJson(AddItemResponse(42)) mustBe Json.obj("authReqId" -> 42)
    }

    "read -1 for a duplicate" in {
      Json.obj("authReqId" -> -1).as[AddItemResponse] mustBe AddItemResponse(-1)
    }

    "fail to read when authReqId is missing" in {
      Json.obj().validate[AddItemResponse] mustBe a[JsError]
    }
  }
}
