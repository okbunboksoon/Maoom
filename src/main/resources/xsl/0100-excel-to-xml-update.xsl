<?xml version="1.0" encoding="UTF-8"?>
<xsl:stylesheet version="2.0"
  xmlns:xsl="http://www.w3.org/1999/XSL/Transform"
  xmlns:ss="urn:schemas-microsoft-com:office:spreadsheet"
  xmlns:xs="http://www.w3.org/2001/XMLSchema"
  xmlns:f="urn:f"
  xmlns:saxon="http://saxon.sf.net/"
  exclude-result-prefixes="ss xs f saxon">

  <xsl:output method="xml" indent="yes" encoding="UTF-8"/>
  <xsl:strip-space elements="*"/>

  <xsl:param name="CONCEPT_ID" as="xs:string" select="'t00000'"/>
  <xsl:param name="TITLE" as="xs:string" select="'Foreword'"/>

  <!-- ====== 셀 찾기 함수 ====== -->
  <xsl:function name="f:cell-at" as="element(ss:Cell)?">
    <xsl:param name="cells" as="element(ss:Cell)*"/>
    <xsl:param name="n" as="xs:integer"/>
    <xsl:param name="next-column" as="xs:integer"/>
    <xsl:if test="exists($cells)">
      <xsl:variable name="cell" select="$cells[1]"/>
      <xsl:variable name="column" select="if ($cell/@ss:Index)
        then xs:integer($cell/@ss:Index) else $next-column"/>
      <xsl:sequence select="if ($column = $n) then $cell
        else if ($column &lt; $n) then f:cell-at(subsequence($cells, 2), $n, $column + 1)
        else ()"/>
    </xsl:if>
  </xsl:function>

  <!-- ====== 문자열을 XML fragment로 파싱 ====== -->
 <!--
  <xsl:function name="f:to-nodes" as="node()*">
    <xsl:param name="s" as="xs:string"/>
-->
    <!-- wrapper 필수 -->
   <!--
    <xsl:variable name="wrapped"
      select="concat('&lt;w&gt;', $s, '&lt;/w&gt;')" />

    <xsl:sequence select="saxon:parse($wrapped)/w/node()"/>
  </xsl:function>
-->
<xsl:function name="f:to-nodes" as="item()*">
    <xsl:param name="s" as="xs:string"/>

    <xsl:choose>

        <!-- 문장 중간에 인라인 XML 태그가 있어도 fragment로 parse한다. -->
        <xsl:when test="
            matches(
                $s,
                '&lt;/?[A-Za-z][A-Za-z0-9:_-]*(\s+[^&gt;]*)?&gt;'
            )
        ">

			<!-- Data 노드에서 이미 디코딩된 일반 & 문자를 다시 escape한다. -->
			<xsl:variable name="escaped"
				select="replace($s, '&amp;', '&amp;amp;')"/>
            <xsl:variable name="wrapped"
                select="concat('&lt;w&gt;', $escaped, '&lt;/w&gt;')" />

            <xsl:sequence
                select="saxon:parse($wrapped)/w/node()"/>

        </xsl:when>

        <!-- 일반 문자열 -->
        <xsl:otherwise>
            <xsl:value-of select="$s"/>
        </xsl:otherwise>

    </xsl:choose>

</xsl:function>

  <!-- ====== 메인 ====== -->
  <xsl:template match="/">
    <concept id="{$CONCEPT_ID}">
      <title><xsl:value-of select="$TITLE"/></title>
      <conbody>

        <!-- 첫 행은 as-is/to-be 헤더이므로 변환 대상에서 제외한다. -->
        <xsl:variable name="rows" select="(//ss:Worksheet)[1]/ss:Table/ss:Row"/>
        <xsl:variable name="header" select="$rows[1]/ss:Cell"/>
        <xsl:variable name="to-be-column" as="xs:integer"
          select="if (lower-case(normalize-space(f:cell-at($header, 3, 1)/ss:Data)) = 'to-be') then 3
                  else if (lower-case(normalize-space(f:cell-at($header, 2, 1)/ss:Data)) = 'to-be') then 2
                  else 3"/>
        <xsl:for-each select="$rows[position() gt 1]">

          <xsl:variable name="old-raw"
            select="string(f:cell-at(ss:Cell, $to-be-column - 1, 1)/ss:Data)"/>

          <xsl:variable name="new-raw"
            select="string(f:cell-at(ss:Cell, $to-be-column, 1)/ss:Data)"/>

          <xsl:if test="normalize-space($old-raw) != ''
                        or normalize-space($new-raw) != ''">

            <p>
              <draft-comment>
                <xsl:sequence select="f:to-nodes($old-raw)"/>
              </draft-comment>

              <ph outputclass="new">
                <xsl:sequence select="f:to-nodes($new-raw)"/>
              </ph>
            </p>

          </xsl:if>

        </xsl:for-each>

      </conbody>
    </concept>
  </xsl:template>

</xsl:stylesheet>
