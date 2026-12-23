# Copyright (c) 2024. All rights reserved.
# DO NOT ALTER OR REMOVE COPYRIGHT NOTICES OR THIS FILE HEADER.
#
# This code is free software; you can redistribute it and/or modify it
# nder the terms of the GNU General Public License version 3 only, as
# published by the Free Software Foundation.
#
# This code is distributed for educational purposes only, but WITHOUT
# ANY WARRANTY; See the GNU General Public License version 3 for more
# details (a copy is included in the LICENSE file that
# accompanied this code).
# tests/test_calculator_mock.py
"""
Mock tests: the Python counterpart of CalculatorMockitoTest.java.

The LoggingService is replaced by a unittest.mock.Mock. Each test follows the
four phases: setup (create the mock and the calculator), exercise (call one
operation), verify (assert the result AND the interaction with the mock),
teardown (nothing to do here).
"""

import unittest
from unittest.mock import Mock, call, create_autospec

from calculator.calculator import Calculator, LoggingService


class TestCalculatorWithMockedLogger(unittest.TestCase):

    def setUp(self):
        # create_autospec: the mock only accepts calls that LoggingService defines,
        # so a typo like logger.lgo(...) fails instead of passing silently.
        self.logging_service = create_autospec(LoggingService, instance=True)
        self.calculator = Calculator(self.logging_service)

    def test_add_logs_the_operation(self):
        self.assertEqual(self.calculator.add(1, 2, 3), 6)
        self.logging_service.log.assert_called_once_with(
            "Adding numbers: 1.0, 2.0, 3.0 = 6.0"
        )

    def test_subtract_logs_the_operation(self):
        self.assertEqual(self.calculator.subtract(10, 3, 2), 5)
        self.logging_service.log.assert_called_once_with(
            "Subtracting numbers: 10.0, 3.0, 2.0 = 5.0"
        )

    def test_multiply_logs_the_operation(self):
        self.assertEqual(self.calculator.multiply(2, 3, 4), 24)
        self.logging_service.log.assert_called_once_with(
            "Multiplying numbers: 2.0, 3.0, 4.0 = 24.0"
        )

    def test_divide_logs_the_operation(self):
        self.assertEqual(self.calculator.divide(100, 5, 2), 10)
        self.logging_service.log.assert_called_once_with(
            "Dividing numbers: 100.0, 5.0, 2.0 = 10.0"
        )

    def test_division_by_zero_is_logged_and_raised(self):
        with self.assertRaises(ZeroDivisionError):
            self.calculator.divide(10, 0)
        # The failure is logged, but no result message is written.
        self.logging_service.log.assert_called_once_with("Attempted division by zero.")

    def test_every_operation_is_logged_in_order(self):
        self.calculator.add(1, 1)
        self.calculator.multiply(2, 2)
        self.assertEqual(
            self.logging_service.log.call_args_list,
            [
                call("Adding numbers: 1.0, 1.0 = 2.0"),
                call("Multiplying numbers: 2.0, 2.0 = 4.0"),
            ],
        )

    def test_a_failing_logger_does_not_hide_the_failure(self):
        # Stub behaviour: the dependency raises. The calculator does not swallow it.
        self.logging_service.log.side_effect = IOError("disk full")
        with self.assertRaises(IOError):
            self.calculator.add(1, 2)


class TestCalculatorWithoutLogger(unittest.TestCase):

    def test_works_without_a_logging_service(self):
        self.assertEqual(Calculator().add(1, 2), 3)

    def test_plain_mock_accepts_anything(self):
        # Contrast with create_autospec above: a plain Mock records any call,
        # even to methods LoggingService does not have.
        logger = Mock()
        Calculator(logger).add(1, 2)
        logger.log.assert_called_once()
        logger.not_a_method()  # no error: this is why autospec is safer


if __name__ == "__main__":
    unittest.main()
