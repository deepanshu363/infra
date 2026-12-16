using RadarBackend.Models.Entities;

namespace RadarBackend.Models.Output.InterOp
{
    public class InterOpTestRecordDto : Dto<int>
    {
        public string Architecture { get; set; }
        public int Id { get; set; }
        public string Platform { get; set; }
        public string Result { get; set; }
        public string Type { get; set; }
        public string URL { get; set; }
        public IEnumerable<InterOpTestSuiteDto> Suites { get; set; }

        public override int Identity() => Id;

        public static InterOpTestRecordDto Create(InterOpTestRecord r) =>
            new InterOpTestRecordDto
            {
                Id = r.Id,
                Platform = r.Platform,
                Architecture = r.Architecture,
                URL = r.Url,
                Result = r.Result,
                Type = r.Type,
            };
    }
}
