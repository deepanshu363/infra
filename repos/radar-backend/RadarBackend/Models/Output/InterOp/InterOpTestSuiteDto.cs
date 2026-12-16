using RadarBackend.Models.Entities;

namespace RadarBackend.Models.Output.InterOp
{
    public class InterOpTestSuiteDto : Dto<int>
    {
        public int Id { get; set; }
        public string Name { get; set; }
        public int TotalTests { get; set; }
        public int Passed { get; set; }
        public int Failed { get; set; }
        public string Result { get; set; }

        public override int Identity() => Id;

        public static InterOpTestSuiteDto Create(InterOpTestSuite s) =>
            new InterOpTestSuiteDto
            {
                Id = s.Id,
                Name = s.Name,
                TotalTests = s.TotalNumberOfTests,
                Passed = s.Passed,
                Failed = s.Failed,
                Result = s.Result,
            };
    }
}
