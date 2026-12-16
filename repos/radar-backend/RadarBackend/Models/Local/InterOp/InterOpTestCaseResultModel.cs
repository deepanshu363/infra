using System.ComponentModel.DataAnnotations;

namespace RadarBackend.Models.Local.InterOp
{
    /// <summary>
    /// Represents an individual InterOp test case
    /// </summary>
    public class InterOpTestCaseResultModel
    {
        /// <summary>
        /// The ID of the overall InterOp test record to associate this result with
        /// </summary>
        public required int TestRecordId { get; set; }

        /// <summary>
        /// The name of the test suite that this test is from
        /// </summary>
        [Required(AllowEmptyStrings = false)]
        public required string TestSuiteName { get; set; }

        /// <summary>
        /// The result of this test case
        /// </summary>
        [Required(AllowEmptyStrings = false)]
        public required string TestCaseResult { get; set; }
    }
}
