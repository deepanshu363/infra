using System.ComponentModel.DataAnnotations;

namespace RadarBackend.Models.Local.InterOp
{
    /// <summary>
    /// Represents an InterOp test record result
    /// </summary>
    public class InterOpTestRecordResultModel
    {
        /// <summary>
        /// The ID of the overall InterOp test record to associate this result with
        /// </summary>
        public required int TestRecordID { get; set; }

        /// <summary>
        /// The test result
        /// </summary>
        [Required(AllowEmptyStrings = false)]
        public required string TestResult { get; set; }
    }
}
