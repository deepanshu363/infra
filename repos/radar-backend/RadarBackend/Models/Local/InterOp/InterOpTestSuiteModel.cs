using System.ComponentModel.DataAnnotations;

namespace RadarBackend.Models.Local.InterOp
{
    /// <summary>
    /// Represents an InterOp test suite within a test run for a build
    /// </summary>
    public class InterOpTestSuiteModel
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
    }
}
