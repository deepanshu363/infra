using RadarBackend.Models.Entities;

namespace RadarBackend.Models.Output.Test
{
    public class TestRecordDto : Dto<int>
    {
        public string Architecture { get; set; }
        public int BuildRecordId { get; set; }
        public string Platform { get; set; }
        public string Result { get; set; }
        public int TestRecordId { get; set; }
        public string TestType { get; set; }
        public string URL { get; set; }
        public IEnumerable<TestSuiteDto> TestSuites { get; set; }

        public override int Identity() => TestRecordId;

        public static TestRecordDto Create(TestRecord r) =>
            new TestRecordDto
            {
                Architecture = r.Architecture,
                BuildRecordId = r.BuildRecordId,
                Platform = r.Platform,
                Result = r.Result?.ToUpper(),
                TestRecordId = r.TestRecordId,
                TestType = r.TestType,
                URL = r.Url,
            };
    }
}
