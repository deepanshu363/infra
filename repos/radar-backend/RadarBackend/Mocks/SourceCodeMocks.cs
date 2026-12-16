using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Bom;

namespace RadarBackend.Mocks
{
    public class SourceCodeMocks
    {
        public static SourceCode GetSourceCode(int id = 3501, int github_id = 1101) =>
            new SourceCode
            {
                Id = id,
                GithubInstanceId = github_id,
                ScmCommit = $"test_commit_{id}",
                ScmPath = $"test_path_{id}",
            };

        public static IEnumerable<SourceCode> GetSourceCodes() => [GetSourceCode(3501), GetSourceCode(3502), GetSourceCode(3503, 1102)];

        public static FlatSourceCode GetFlatSourceCode(int id = 3501, int github_id = 1101) =>
            new FlatSourceCode { SourceCode = GetSourceCode(id, github_id), GithubInstance = GithubMocks.GetInstance(github_id) };
    }
}
