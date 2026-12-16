using RadarBackend.Models.Entities;

namespace RadarBackend.Models.Output.Test
{
    public class TestSuiteDto : Dto<int>
    {
        public int TestRecordId { get; set; }
        public int TestSuiteId { get; set; }
        public string TestSuiteName { get; set; }
        public int TotalNumberOfTests { get; set; }
        public IEnumerable<TestCaseResultDto> TestCaseResults { get; set; }

        public override int Identity() => TestSuiteId;

        public static TestSuiteDto Create(TestSuite s) =>
            new TestSuiteDto
            {
                TestRecordId = s.TestRecordId,
                TestSuiteId = s.TestSuiteId,
                TestSuiteName = s.TestSuiteName,
                TotalNumberOfTests = s.TotalNumberOfTests,
            };
    }
}
