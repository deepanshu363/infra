using RadarBackend.Models.Entities;

namespace RadarBackend.Models.Output.Test
{
    public class TestCaseResultDto : Dto<int>
    {
        public string Name { get; set; }
        public string Result { get; set; }
        public int TestResultId { get; set; }

        public override int Identity() => TestResultId;

        public static TestCaseResultDto Create(TestCaseResult t) =>
            new TestCaseResultDto
            {
                Name = t.Name,
                Result = t.Result?.ToUpper(),
                TestResultId = t.TestResultId,
            };
    }
}
