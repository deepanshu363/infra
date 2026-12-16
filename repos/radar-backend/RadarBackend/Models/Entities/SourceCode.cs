using System;
using System.Collections.Generic;
using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;
using Microsoft.EntityFrameworkCore;

namespace RadarBackend.Models.Entities;

[Table("SourceCode")]
[Index("GithubInstanceId", "ScmPath", "ScmCommit", Name = "IX_SourceCode_Composite", IsUnique = true)]
public partial class SourceCode
{
    [Key]
    public int Id { get; set; }

    public int GithubInstanceId { get; set; }

    [StringLength(500)]
    public string ScmPath { get; set; } = null!;

    [StringLength(80)]
    public string ScmCommit { get; set; } = null!;

    [InverseProperty("SourceCode")]
    public virtual ICollection<CodeExport> CodeExports { get; set; } = new List<CodeExport>();

    [ForeignKey("GithubInstanceId")]
    [InverseProperty("SourceCodes")]
    public virtual GithubInstance GithubInstance { get; set; } = null!;

    [InverseProperty("SourceCode")]
    public virtual ICollection<QwietAiScan> QwietAiScans { get; set; } = new List<QwietAiScan>();
}
