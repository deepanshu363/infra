using System.Web;
using RadarBackend.Models.Local.Bom;
using RadarBackend.Models.Local.QwietAi;
using RadarBackend.Models.Output.Bom;

namespace RadarBackend.Models.Output.QwietAi
{
    public class QwietAiScanDto : Dto<int>
    {
        public string AppName { get; set; }
        public int Id { get; set; }
        public string? Branch { get; set; }
        public string Url { get; set; }
        public string Location { get; set; }
        public int BuildRecordId { get; set; }
        public DateTime Timestamp { get; set; }
        public SourceCodeDto SourceCode { get; set; }

        public override int Identity() => Id;

        public static QwietAiScanDto Create(FlatQwietAiScan flatScan) =>
            new QwietAiScanDto
            {
                AppName = flatScan.QwietAiScan.AppName,
                Id = flatScan.QwietAiScan.Id,
                Branch = flatScan.QwietAiScan.Branch,
                Url = string.Format(
                    "https://app.shiftleft.io/apps/{0}/summary?scan={1}",
                    HttpUtility.UrlEncode(flatScan.QwietAiScan.AppName),
                    flatScan.QwietAiScan.Id
                ),
                Location = flatScan.QwietAiScan.Location,
                BuildRecordId = flatScan.QwietAiScan.BuildRecordId,
                Timestamp = flatScan.QwietAiScan.Timestamp,
                SourceCode = SourceCodeDto.Create(
                    new FlatSourceCode { SourceCode = flatScan.SourceCode, GithubInstance = flatScan.GithubInstance }
                ),
            };
    }
}
