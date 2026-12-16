using System.ComponentModel.DataAnnotations;

namespace RadarBackend.Models.Local.Test
{
    /// <summary>
    /// Represents a test suite within a test run for a build
    /// </summary>
    public class TestSuiteModel
    {
        /// <summary>
        /// The name of the test suite
        /// </summary>
        [Required(AllowEmptyStrings = false)]
        [StringLength(500)]
        public required string TestSuiteName { get; set; }

        /// <summary>
        /// The total number of tests in this test suite
        /// </summary>
        public required int TotalNumberOfTests { get; set; }

        /// <summary>
        /// Test cases
        /// </summary>
        public required IEnumerable<TestCaseModel> TestCases { get; set; }
    }
}
