param(
    [string]$OutputPath = (Join-Path $PSScriptRoot '..\docs\vietnam-tourism-catalog-import.csv')
)

$ErrorActionPreference = 'Stop'
$pageResults = foreach ($page in 1..72) {
    $url = if ($page -eq 1) { 'https://csdl.vietnamtourism.gov.vn/dest' } else { "https://csdl.vietnamtourism.gov.vn/dest?page=$page" }
    for ($attempt = 1; $attempt -le 4; $attempt++) {
        try {
            $html = (Invoke-WebRequest -Uri $url -UseBasicParsing -TimeoutSec 30).Content
            [pscustomobject]@{ Page = $page; Html = $html }
            break
        } catch {
            if ($attempt -eq 4) { throw "Could not fetch catalog page ${page}: $($_.Exception.Message)" }
            Start-Sleep -Milliseconds (500 * $attempt)
        }
    }
}

if ($pageResults.Count -ne 72) { throw "Expected 72 catalog pages, received $($pageResults.Count)" }

$provinceAliases = @{
    'Bà Rịa - Vũng Tàu'='Thành phố Hồ Chí Minh'; 'Bà Rịa-Vũng Tàu'='Thành phố Hồ Chí Minh';
    'Bắc Giang'='Bắc Ninh'; 'Bắc Kạn'='Thái Nguyên'; 'Bạc Liêu'='Cà Mau'; 'Bến Tre'='Vĩnh Long';
    'Bình Định'='Gia Lai'; 'Bình Dương'='Thành phố Hồ Chí Minh'; 'Bình Phước'='Đồng Nai';
    'Bình Thuận'='Lâm Đồng'; 'Đắk Nông'='Lâm Đồng'; 'Hà Giang'='Tuyên Quang'; 'Hà Nam'='Ninh Bình';
    'Hải Dương'='Hải Phòng'; 'Hậu Giang'='Cần Thơ'; 'Hòa Bình'='Phú Thọ'; 'Kiên Giang'='An Giang';
    'Kon Tum'='Quảng Ngãi'; 'Long An'='Tây Ninh'; 'Nam Định'='Ninh Bình'; 'Ninh Thuận'='Khánh Hòa';
    'Phú Yên'='Đắk Lắk'; 'Quảng Bình'='Quảng Trị'; 'Quảng Nam'='Đà Nẵng'; 'Sóc Trăng'='Cần Thơ';
    'Thái Bình'='Hưng Yên'; 'Thừa Thiên Huế'='Huế'; 'Tiền Giang'='Đồng Tháp'; 'Trà Vinh'='Vĩnh Long';
    'Vĩnh Phúc'='Phú Thọ'; 'Yên Bái'='Lào Cai';
    'An Giang'='An Giang'; 'Cà Mau'='Cà Mau'; 'Cần Thơ'='Cần Thơ'; 'Cao Bằng'='Cao Bằng';
    'Đà Nẵng'='Đà Nẵng'; 'Đắk Lắk'='Đắk Lắk'; 'Điện Biên'='Điện Biên'; 'Đồng Nai'='Đồng Nai';
    'Đồng Tháp'='Đồng Tháp'; 'Gia Lai'='Gia Lai'; 'Hà Nội'='Hà Nội'; 'Hà Tĩnh'='Hà Tĩnh';
    'Hải Phòng'='Hải Phòng'; 'Hưng Yên'='Hưng Yên'; 'Khánh Hòa'='Khánh Hòa'; 'Lai Châu'='Lai Châu';
    'Lâm Đồng'='Lâm Đồng'; 'Lạng Sơn'='Lạng Sơn'; 'Lào Cai'='Lào Cai'; 'Nghệ An'='Nghệ An';
    'Ninh Bình'='Ninh Bình'; 'Phú Thọ'='Phú Thọ'; 'Quảng Ngãi'='Quảng Ngãi'; 'Quảng Ninh'='Quảng Ninh';
    'Quảng Trị'='Quảng Trị'; 'Sơn La'='Sơn La'; 'Tây Ninh'='Tây Ninh'; 'Thái Nguyên'='Thái Nguyên';
    'Thanh Hóa'='Thanh Hóa'; 'Huế'='Huế'; 'Tuyên Quang'='Tuyên Quang'; 'Vĩnh Long'='Vĩnh Long';
    'Thành phố Hồ Chí Minh'='Thành phố Hồ Chí Minh'
}
$provinceKeys = @($provinceAliases.Keys | Sort-Object Length -Descending)
$seen = @{}
$rows = [System.Collections.Generic.List[object]]::new()

foreach ($page in $pageResults) {
    $listingMatches = [regex]::Matches($page.Html, '<h4><a href="/dest/\?item=(?<id>\d+)">(?<name>[\s\S]*?)</a>')
    for ($i = 0; $i -lt $listingMatches.Count; $i++) {
        $match = $listingMatches[$i]
        $sourceId = $match.Groups['id'].Value
        if ($seen.ContainsKey($sourceId)) { continue }
        $seen[$sourceId] = $true
        $name = [System.Net.WebUtility]::HtmlDecode(([regex]::Replace($match.Groups['name'].Value, '<[^>]+>', ' '))).Trim()
        $start = $match.Index + $match.Length
        $end = if ($i + 1 -lt $listingMatches.Count) { $listingMatches[$i + 1].Index } else { [Math]::Min($page.Html.Length, $start + 1800) }
        $block = $page.Html.Substring($start, [Math]::Max(0, $end - $start))
        $addressMatch = [regex]::Match($block, 'Địa chỉ:\s*(?<address>[\s\S]*?)</span>', [System.Text.RegularExpressions.RegexOptions]::IgnoreCase)
        $address = if ($addressMatch.Success) { [System.Net.WebUtility]::HtmlDecode(([regex]::Replace($addressMatch.Groups['address'].Value, '<[^>]+>', ' '))).Trim() } else { '' }
        $city = 'Chưa xác định'
        foreach ($alias in $provinceKeys) {
            if ($address.IndexOf($alias, [StringComparison]::OrdinalIgnoreCase) -ge 0) { $city = $provinceAliases[$alias]; break }
        }

        $text = "$name $address".ToLowerInvariant()
        $category = if ($text -match 'thác|vườn quốc gia|rừng|hồ|núi|hang|động|biển|vịnh|đảo|bãi|suối|sinh thái|khu bảo tồn|công viên') { 'NATURE' }
                    elseif ($text -match 'chợ|ẩm thực|món ăn|làng chài|đặc sản') { 'FOOD' }
                    elseif ($text -match 'làng nghề|chùa|đền|lăng|nhà thờ|di tích|bảo tàng|hội quán|đình|di sản|tưởng niệm') { 'CULTURE' }
                    elseif ($text -match 'mua sắm|trung tâm thương mại') { 'SHOPPING' }
                    else { 'SIGHTSEEING' }
        $topic = switch ($category) {
            'NATURE' { 'thiên nhiên' }
            'FOOD' { 'ẩm thực và đời sống địa phương' }
            'CULTURE' { 'văn hóa và di sản' }
            'SHOPPING' { 'mua sắm' }
            default { 'tham quan' }
        }
        $description = if ($address) { "Điểm đến được CSDL ngành Du lịch Việt Nam liệt kê tại $address." } else { 'Điểm đến được CSDL ngành Du lịch Việt Nam liệt kê; địa chỉ chi tiết chưa được cung cấp.' }
        $review = "Review biên tập sơ bộ: $name được xếp vào nhóm $topic tại $city. Danh mục nguồn chỉ cung cấp thông tin nhận diện cơ bản; chưa có đánh giá khách hoặc dữ liệu đủ để kết luận về trải nghiệm, giờ mở cửa hay mùa tham quan."
        $tags = @($category.ToLowerInvariant(), $city) -join ','
        $rows.Add([pscustomobject]@{
            source_id = $sourceId; name = $name; description = $description; editorial_review = $review
            address = $(if ($address) { $address } else { $city }); city = $city; country = 'Việt Nam'; category = $category
            latitude = ''; longitude = ''; tags = $tags; source = 'vietnamtourism-catalog'
        })
    }
}

if ($rows.Count -lt 1000) { throw "Only parsed $($rows.Count) catalog entries; refusing to export incomplete data" }
$parent = Split-Path -Parent $OutputPath
New-Item -ItemType Directory -Force -Path $parent | Out-Null
$rows | Export-Csv -LiteralPath $OutputPath -NoTypeInformation -Encoding utf8NoBOM
Write-Output "Parsed $($rows.Count) unique catalog entries from 72 pages. Source page advertises 1,078 total; the visible paginated links may differ by one. CSV: $([IO.Path]::GetFullPath($OutputPath))"
