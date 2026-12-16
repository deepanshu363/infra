using System.ComponentModel.DataAnnotations;

namespace RadarBackend.Models.Local.Test
{
    /// <summary>
    /// Represents a test record result
    /// </summary>
    public class TestRecordResultModel
    {
        /// <summary>
        /// The ID of the overall test record to associate this result with
        /// </summary>
        public required int TestRecordID { get; set; }

        /// <summary>
        /// The test result
        /// </summary>
        [Required(AllowEmptyStrings = false)]
        public required string TestResult { get; set; }
    }
}
