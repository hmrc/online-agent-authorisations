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
import play.api.libs.json.{JsError, Json}

class GetItemsSpec extends AnyWordSpec with Matchers {

  "GetItemsRequest (JSON)" should {
    "read and write the request" in {
      val json = Json.obj("agentId" -> "AGENTCODE1", "status" -> 1, "startCount" -> 0, "incCount" -> 30)

      json.as[GetItemsRequest] mustBe GetItemsRequest("AGENTCODE1", 1, 0, 30)
      Json.toJson(GetItemsRequest("AGENTCODE1", 1, 0, 30)) mustBe json
    }

    "fail to read when a field is missing" in {
      Json.obj("agentId" -> "AGENTCODE1").validate[GetItemsRequest] mustBe a[JsError]
    }
  }

  "GetItemsResponse (JSON)" should {
    "read and write the total and the requests" in {
      val json = Json.obj(
        "totalItems" -> 2,
        "requests"   -> Json.arr(Json.obj("authReqId" -> 42, "service" -> "SA", "status" -> 1))
      )

      json.as[GetItemsResponse] mustBe GetItemsResponse(2, Seq(AuthRequestItem(42, "SA", 1)))
      Json.toJson(GetItemsResponse(2, Seq(AuthRequestItem(42, "SA", 1)))) mustBe json
    }

    "read an empty page" in {
      Json.obj("totalItems" -> 0, "requests" -> Json.arr()).as[GetItemsResponse] mustBe GetItemsResponse(0, Nil)
    }

    "fail to read when totalItems is missing" in {
      Json.obj("requests" -> Json.arr()).validate[GetItemsResponse] mustBe a[JsError]
    }
  }
}
