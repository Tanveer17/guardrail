package core

import dev.guardrail.Context
import dev.guardrail.generators.{ Server, Servers }
import dev.guardrail.generators.scala.ScalaGeneratorMappings.scalaInterpreter
import org.scalatest.funsuite.AnyFunSuite
import org.scalatest.matchers.should.Matchers
import support.SwaggerSpecRunner

/** Responses defined via `$$ref: '#/components/responses/...'` must keep their payload types.
  *
  * swagger-parser 2.1.45 no longer inlines response component refs under setResolve(true) (2.1.19 did), so guardrail has to dereference them itself; without
  * that, referenced error responses silently degrade to payload-less case objects.
  */
class ResponseComponentRefTest extends AnyFunSuite with Matchers with SwaggerSpecRunner {

  val spec: String = s"""
    |openapi: 3.0.3
    |info:
    |  title: ref-responses
    |  version: v1
    |paths:
    |  /foo:
    |    get:
    |      x-jvm-package: foo
    |      operationId: getFoo
    |      responses:
    |        '200':
    |          description: ok
    |        '400':
    |          $$ref: '#/components/responses/BadRequestResponse'
    |components:
    |  responses:
    |    BadRequestResponse:
    |      description: bad request
    |      headers:
    |        x-error-code:
    |          required: true
    |          schema:
    |            type: string
    |      content:
    |        application/json:
    |          schema:
    |            $$ref: '#/components/schemas/Err'
    |  schemas:
    |    Err:
    |      type: object
    |      properties:
    |        message:
    |          type: string
    |""".stripMargin

  test("responses referenced from components keep their payload and headers") {
    val (
      _,
      _,
      Servers(Server(_, _, _, genResource :: Nil) :: Nil, Nil)
    ) = runSwaggerSpec(scalaInterpreter)(spec)(Context.empty, "akka-http")

    val resourceSyntax = genResource.syntax

    // payload type from the referenced component response, plus its required header
    resourceSyntax should include("case class GetFooResponseBadRequest(value: Err, xErrorCodeHeader: String)")
  }
}
