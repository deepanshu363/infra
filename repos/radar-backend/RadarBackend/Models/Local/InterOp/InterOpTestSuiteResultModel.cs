using System.ComponentModel.DataAnnotations;

namespace RadarBackend.Models.Local.InterOp
{
    /// <summary>
    /// Represents an individual InterOp test suite
    /// </summary>
    public class InterOpTestSuiteResultModel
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
        /// The number of passed test cases
        /// </summary>
        [Required]
        public int Passed { get; set; }

        /// <summary>
        /// The number of failed test cases
        /// </summary>
        public required int Failed { get; set; }

        /// <summary>
        /// The test suite result
        /// </summary>
        [Required(AllowEmptyStrings = false)]
        public required string Result { get; set; }
    }
}
