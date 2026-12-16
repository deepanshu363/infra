using System.ComponentModel.DataAnnotations;

namespace RadarBackend.Models.Local.Test
{
    /// <summary>
    /// Represents an individual test case
    /// </summary>
    public class TestCaseResultModel
    {
        /// <summary>
        /// The ID of the overall test record to associate this result with
        /// </summary>
        public required int TestRecordId { get; set; }

        /// <summary>
        /// The name of the test suite that this test is from
        /// </summary>
        [Required(AllowEmptyStrings = false)]
        public required string TestSuiteName { get; set; }

        /// <summary>
        /// The name of this test case
        /// </summary>
        [Required(AllowEmptyStrings = false)]
        [StringLength(1000)]
        public required string TestCaseName { get; set; }

        /// <summary>
        /// The result of this test case
        /// </summary>
        [Required(AllowEmptyStrings = false)]
        public required string TestCaseResult { get; set; }
    }
}
