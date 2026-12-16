using System.ComponentModel.DataAnnotations;

namespace RadarBackend.Models.Local.Test
{
    /// <summary>
    /// Represents an individual test case
    /// </summary>
    public class TestCaseModel
    {
        /// <summary>
        /// The name of this test case
        /// </summary>
        [Required(AllowEmptyStrings = false)]
        [StringLength(1000)]
        public required string TestCaseName { get; set; }

        /// <summary>
        /// The result of this test case
        /// </summary>
        public string? TestCaseResult { get; set; }
    }
}
