import XCTest

final class iosAppUITests: XCTestCase {
    private var app: XCUIApplication!

    override func setUpWithError() throws {
        continueAfterFailure = false
        app = XCUIApplication()
        app.launch()
    }

    override func tearDownWithError() throws {
        if let testRun = testRun, testRun.failureCount > 0 {
            attachScreenshot(name: "failure-\(name)")
        }
    }

    private func element(_ identifier: String) -> XCUIElement {
        app.descendants(matching: .any).matching(identifier: identifier).firstMatch
    }

    private func attachScreenshot(name: String) {
        let attachment = XCTAttachment(screenshot: XCUIScreen.main.screenshot())
        attachment.name = name
        attachment.lifetime = .keepAlways
        add(attachment)
    }

    private func waitAndTap(_ identifier: String, timeout: TimeInterval = 10) {
        let target = element(identifier)
        XCTAssertTrue(target.waitForExistence(timeout: timeout), "Expected element '\(identifier)' to exist")
        target.tap()
    }

    private func typeIntoField(_ identifier: String, text: String, replaceExisting: Bool = false) {
        let field = element(identifier)
        XCTAssertTrue(field.waitForExistence(timeout: 10), "Expected input field '\(identifier)' to exist")
        if replaceExisting {
            let rightEdge = field.coordinate(withNormalizedOffset: CGVector(dx: 0.9, dy: 0.5))
            rightEdge.tap()
            let deletes = String(repeating: XCUIKeyboardKey.delete.rawValue, count: 10)
            field.typeText(deletes + text)
        } else {
            field.tap()
            field.typeText(text)
        }
    }

    private func assertElementContainsText(_ identifier: String, expected: String, timeout: TimeInterval = 5) {
        let target = element(identifier)
        XCTAssertTrue(target.waitForExistence(timeout: timeout), "Expected element '\(identifier)' to exist")
        let deadline = Date().addingTimeInterval(timeout)
        while Date() < deadline {
            let label = target.label
            let value = (target.value as? String) ?? ""
            if label.contains(expected) || value.contains(expected) {
                return
            }
            RunLoop.current.run(until: Date().addingTimeInterval(0.1))
        }
        let finalLabel = target.label
        let finalValue = (target.value as? String) ?? ""
        XCTFail("Element '\(identifier)' did not contain '\(expected)'. label='\(finalLabel)', value='\(finalValue)'")
    }

    func testDeveloperMenuSwitchAndRestore() throws {
        waitAndTap("ios_launcher_dev_menu_button")

        let metadataHeader = app.staticTexts["体验包信息"]
        XCTAssertTrue(metadataHeader.waitForExistence(timeout: 10), "Developer menu metadata should be visible")

        waitAndTap("dev_menu_scenario_finale_break_perfect_1_score_2550")
        waitAndTap("dev_menu_apply_button")

        waitAndTap("finale_calculate_button")
        assertElementContainsText("finale_result_value", expected: "100.7500%")

        waitAndTap("maimai_top_bar_back")
        XCTAssertTrue(element("ios_launcher_dev_menu_button").waitForExistence(timeout: 10))

        waitAndTap("ios_launcher_dev_menu_button")
        waitAndTap("dev_menu_restore_default_button")
        XCTAssertTrue(element("dev_menu_status_message").waitForExistence(timeout: 5))
        assertElementContainsText("dev_menu_status_message", expected: "已恢复默认场景")

        waitAndTap("maimai_top_bar_back")
        XCTAssertTrue(element("ios_launcher_finale_button").waitForExistence(timeout: 10))
    }

    func testFinaleToDxManualSmokeFlow() throws {
        waitAndTap("ios_launcher_finale_button")

        // 1. Empty input -> error shown, result remains "—"
        waitAndTap("finale_calculate_button")
        XCTAssertTrue(element("finale_no_judgments_error").waitForExistence(timeout: 5))
        assertElementContainsText("finale_result_value", expected: "—")

        // 2. TAP PERFECT = 1 -> 100.0000%
        typeIntoField("finale_input_tap_perfect", text: "1")
        waitAndTap("finale_calculate_button")
        assertElementContainsText("finale_result_value", expected: "100.0000%")

        // 3. Clear -> BREAK PERFECT = 1, break score = 2550 -> 100.7500%
        waitAndTap("finale_debug_clear_button")
        typeIntoField("finale_input_break_perfect", text: "1")
        typeIntoField("finale_input_break_score", text: "2550")
        waitAndTap("finale_calculate_button")
        assertElementContainsText("finale_result_value", expected: "100.7500%")

        // 4. Replace break score with 2499 -> error shown and old result cleared
        typeIntoField("finale_input_break_score", text: "2499", replaceExisting: true)
        waitAndTap("finale_calculate_button")
        assertElementContainsText("finale_break_score_supporting", expected: "请检查绝赞总分和 BREAK 判定次数")
        assertElementContainsText("finale_result_value", expected: "—")

        // 5. Keyboard dismissed after calculate, back returns to launcher
        XCTAssertEqual(app.keyboards.count, 0, "Expected keyboard to be dismissed after calculate")
        waitAndTap("maimai_top_bar_back")
        XCTAssertTrue(element("ios_launcher_finale_button").waitForExistence(timeout: 10))
    }
}
